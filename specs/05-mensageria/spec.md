# Especificação 05: mensageria de movimentações (contrato do evento)

**Status:** contrato fechado. O canal é implementado na primeira fatia.
**Referências:** ADR2 — canal de entrega (RabbitMQ no MVP1, Pub/Sub no MVP2), ADR5 — persistência transacional com outbox, RF5 — refletir o lançamento na data de referência, RNF4 — confirmação após gravação durável, RNF6 — efeito único
**Contrato:** `evento-lancamento.schema.json`, nesta mesma pasta

## Escopo

Define o evento que liga a outbox de Lançamentos ao consumidor da Consolidação. No MVP1, o transporte é o RabbitMQ. No MVP2, o transporte passa a ser o Pub/Sub, com o mesmo contrato.

## Campos do evento

| Campo | Tipo | Regra |
|---|---|---|
| `id` | UUID | ID estável do evento, igual ao `id` da outbox. Não muda entre tentativas, nem em reenvios pela DLQ. É a chave de efeito único no consumidor. |
| `versao` | inteiro | Versão do contrato, começando em 1. Mudança incompatível cria uma nova versão, com MAJOR (PM3). |
| `lancamentoId` | UUID | ID do lançamento de origem. |
| `registradoEm` | data e hora (`date-time`, UTC) | Instante do registro do lançamento. Permanece igual nas retentativas e reentregas. É a base da medição de atraso da spec 04. Deve ser o mesmo instante do `registrado_em` do lançamento. |
| `dataReferencia` | data AAAA-MM-DD | Dia de São Paulo cujo movimento líquido é afetado. Pode ser diferente do dia do registro, no caso de um retroativo. |
| `tipo` | `CREDITO` ou `DEBITO` | Sentido do lançamento. |
| `valorCentavos` | inteiro, maior que zero | Valor em centavos. O tipo indica o sentido. |

Um estorno é um lançamento próprio, vinculado ao original (RN2). Por isso ele gera um evento com a mesma forma, e o contrato não muda.

Exemplo:

```json
{
  "id": "5c1e6a9e-3f0b-4d7a-9a52-2f1c7b8d4e10",
  "versao": 1,
  "lancamentoId": "e67132c7-0df1-461b-b8a3-aca24a39cd73",
  "registradoEm": "2026-12-12T19:04:05.123456Z",
  "dataReferencia": "2026-12-12",
  "tipo": "CREDITO",
  "valorCentavos": 2000
}
```

## Regras de entrega

- **Garantia:** entrega pelo menos uma vez. O consumidor torna o efeito único com `eventos_processados`, gravado na mesma transação do efeito (RNF6).
- **Publicação:** o evento é marcado com `publicado_em` só depois da confirmação do broker **e** do roteamento para a fila. Mensagem sem rota não marca o evento. Falhas de publicação ficam pendentes na outbox e são repetidas pelo publicador.
- **Ordem:** o movimento é uma soma por data, que não depende da ordem de chegada. Por isso o contrato não exige ordem entre eventos.
- **Publicador:** processo separado, com um serviço próprio no Docker Compose e uma instância no MVP1. Reutiliza o artefato de Lançamentos com um perfil de execução dedicado. Consulta as pendências periodicamente.
- **Falha de publicação:** o evento permanece pendente na outbox e é repetido na próxima consulta do publicador.
- **Política de consumo, MVP1 (RabbitMQ):** três tentativas totais. A inicial, uma nova após 5 segundos e outra após 15 segundos contados da segunda falha. Se a terceira falhar, o evento segue para a DLQ. O reenvio operacional mantém o `id` original.
- **Política de consumo, MVP2 (Pub/Sub):** a assinatura usará `maxDeliveryAttempts = 5`. A política de retentativa efetiva é registrada na ficha de implantação. A mensagem que esgota as entregas segue para o tópico de falhas, com o `id` original. O reenvio será manual: a equipe de operação executará um comando, com identidade técnica dedicada, que republica o evento no tópico principal com o `id` do contrato. No MVP2, não haverá serviço de reenvio automático. O aceite exige a chegada ao tópico de falhas e o efeito único do reenvio, sem exigir cinco entregas exatas nem a cadência de 5 s e 15 s.
- **Versão desconhecida:** o consumidor não aplica o evento. Ele segue para a DLQ, com a mesma política de consumo.
- **Nomes propostos** (a confirmar na primeira fatia): exchange `caixa.movimentacoes`, routing key `lancamento.registrado`, fila `consolidacao.movimentacoes`, DLQ `consolidacao.movimentacoes.falhas`.

## Estado de publicação e retomada

A migração `V5` adiciona à outbox `publicado_em`, `tentativas`, `proxima_tentativa_em` e `ultimo_erro`. Um evento com `publicado_em` nulo está pendente.

Falha de publicação: o evento grava `tentativas`, `ultimo_erro` e `proxima_tentativa_em`. O `ultimo_erro` registra a última falha observada e é preservado depois da publicação, como histórico de diagnóstico. O estado do evento é definido só por `publicado_em`: um evento com `publicado_em` preenchido está entregue, mesmo que `ultimo_erro` não esteja vazio. A nova tentativa espera 5 s, depois 15 s, depois 45 s, até o teto de 5 min. O publicador busca só pendentes com espera vencida, em ordem de criação, então um evento em espera não bloqueia os seguintes. Falha de broker indisponível interrompe o lote; mensagem sem rota ou recusada afeta só o próprio evento.

Broker fora do ar (MVP1): enquanto a primeira falha de um ciclo indicar indisponibilidade do broker, o ciclo tenta no máximo um evento, o primeiro elegível, e para na falha. Essa é a regra verificável: até uma tentativa por ciclo. A frequência real depende do tempo gasto em cada chamada, porque o intervalo do agendador começa após o fim do ciclo. Com pendências acumuladas, os eventos antigos podem voltar a ficar elegíveis antes de um evento novo ser tentado, então o atraso da primeira tentativa de um evento novo não tem limite estimado. Nenhum evento se perde, e a espera de cada um é individual. Uma pausa global do publicador só entra se a medição com pendências em volume mostrar atraso inaceitável.

- **Base nova:** começa sem eventos. Não há tratamento especial.
- **Base com eventos já gravados:** os eventos existentes na outbox ficam pendentes (`publicado_em` nulo). A `V5` não publica nada por si só. Quando o publicador é ligado sobre essa base, ele publica esses eventos. O consumidor reconhece os que já tiver processado pelo mesmo `evento_id` em `eventos_processados` e não os aplica de novo. Essa reentrega é inofensiva e não exige passo de limpeza. A regra vale enquanto o `evento_id` for o mesmo em toda publicação, e `eventos_processados` não for limpo. Uma rotina de limpeza exige revisar esta regra antes.

## Decisão: instância única do publicador (12/12/2026)

Aceite do risco residual de duplicidade no MVP1.

- O publicador da outbox opera com uma única instância. Essa é uma regra de implantação.
- Uma segunda instância iniciada por engano pode publicar o mesmo evento. O consumidor deduplica pelo ID do evento e preserva o movimento líquido. A cópia é confirmada sem efeito.
- A idempotência continua necessária mesmo com uma instância. Uma falha depois da confirmação do RabbitMQ e antes de gravar `publicado_em` pode levar ao reenvio do mesmo evento.
- A sustentação da decisão está em dois pontos: o teste automatizado `reentregaDoMesmoEventoNaoAlteraOValor` (spec 03, M8), e a execução manual do F2 em 12/12/2026, com duas cópias do mesmo `message_id` aplicadas uma única vez. A evidência está em `docs/05-operacao/evidencias/2026-12-12-cenario-f2-consumidor-parado.md`.
- Qualquer ampliação para múltiplas instâncias exige uma estratégia de aquisição exclusiva das pendências (por exemplo, `FOR UPDATE SKIP LOCKED`) e testes de concorrência e retomada.

## Aceite da primeira fatia

Registrar um crédito de R$ 100,00 e um débito de R$ 40,00 na mesma data de referência. Depois da entrega pelo RabbitMQ, consultar o movimento daquela data e verificar R$ 60,00 (6000 centavos). Reenviar o evento do débito e verificar que o valor continua R$ 60,00. Os dois eventos saem da mesma transação do registro, e o efeito aparece dentro da meta de QA4 (p95 de até 5 s).

## Fora desta spec

- A implantação do Pub/Sub e do endpoint push do MVP2, que pertencem ao plano do MVP2. A política de consumo do MVP2 está nas regras de entrega.
- Reconstrução sob demanda (ADR3), que lê o recorte e não passa por este canal.
