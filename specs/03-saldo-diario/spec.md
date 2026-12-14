# Especificação 03: movimento líquido diário (consulta)

**Status:** pronta para implementação. Substitui a versão com abertura e fechamento.
**Referências:** ADR1 — separação entre registro e consolidação. ADR2 — canal RabbitMQ no MVP1. ADR3 — projeção de leitura na primeira fatia, reconstrução em etapa posterior. ADR6 — autenticação. RF5, RF6, RF7, RF8, RF9, RF12. RN4, RN5. DC1, DC3. QA1, QA3, QA4, QA6. RNF6 — efeito único.
**Contrato:** `openapi.yaml`, nesta mesma pasta (versão 1.0.0)
**Serviço:** `servicos/saldo-diario`, com banco próprio, na porta 8082 do loopback

## Escopo

Este incremento entrega a consulta do movimento líquido diário, por data e por intervalo, e o consumo dos eventos de lançamento pelo RabbitMQ, com efeito único. O movimento líquido de uma data é a soma dos créditos menos os débitos com essa data de referência.

Fica fora deste incremento:

- abertura, fechamento, saldo acumulado e recomposição de saldos. Saem do escopo, e a recomposição sob demanda é etapa posterior (ADR3);
- estornos. Quando existirem, o cálculo já os inclui (RN4), sem mudança de contrato. O incremento de estorno os implementa;
- exportação CSV, em incremento próprio;
- o alerta de atraso, revisado para o RabbitMQ na spec 04.

## Contrato da API

| Rota | Retorno |
|---|---|
| `GET /api/v1/movimentos-diarios/{data}` | Créditos, débitos e movimento líquido da data, em centavos. |
| `GET /api/v1/movimentos-diarios?inicio&fim` | Um item por data do intervalo, em ordem crescente, com datas sem movimentação. |

- Valores em centavos inteiros. Créditos e débitos nunca são negativos. O movimento líquido pode ser negativo.
- **Dia sem movimentação:** todos os valores são zero (RF7). A consulta por data responde `200`.
- **Regra do intervalo (suposição, não requisito):** `inicio` não pode ser posterior a `fim`, e o intervalo tem no máximo 366 dias, contando as duas datas (`fim − inicio + 1 ≤ 366`). Intervalo acima desse limite recebe `400` com `periodo-invalido`.
- **Códigos:** `400` para data mal formada, intervalo inválido ou período invertido. `401` sem credencial ou com senha inválida. `403` com credencial válida sem permissão.
- **Autenticação:** HTTP Basic no MVP1, com as contas `operador` e `consulta`, que só leem. Token do usuário no MVP2 (ADR6).

## Modelo de dados

Migração `V1__cria_projecao.sql`, no banco `saldo`. Esta spec substitui a estrutura anterior, com a migração que a remove.

- `projecao_diaria`: uma linha por data com movimentação. Guarda `data` (chave), `creditos_centavos` e `debitos_centavos`, ambos `BIGINT` sem negativos. Não guarda o movimento líquido, que é calculado na leitura. Uma data sem linha lê zero.
- `eventos_processados`: `evento_id UUID` (chave) e `aplicado_em TIMESTAMPTZ`. Registra cada evento aplicado, para o efeito único.

Saem: `cursor_feed`, `controle_atualizador` e as colunas de abertura e fechamento. O cursor é próprio do feed, que não é o canal adotado (ADR2).

## Consumo dos eventos

- Os eventos chegam pela fila do RabbitMQ, com o contrato da spec 05.
- O efeito e a gravação em `eventos_processados` acontecem na mesma transação. Assim, um evento se aplica uma única vez (RNF6).
- A confirmação ao broker (ack) acontece só depois do commit. Se a transação falha, a mensagem volta para a fila e nada é aplicado.
- Um evento já registrado em `eventos_processados` é confirmado sem efeito.
- Um evento com `tipo` ou `versao` desconhecidos não é ignorado. Ele segue para a fila de falhas, depois das tentativas definidas no plano.

## Regras

- **RN4:** o movimento líquido é a soma dos créditos menos os débitos da data de referência, incluídos os efeitos dos estornos.
- **RN5:** cada data é apurada de forma independente. Não há saldo de abertura nem de fechamento.
- **Retroativo (RF9, QA6):** um lançamento com data passada altera só o movimento daquela data. Os dias seguintes não mudam.
- **Consistência:** a consulta lê apenas a projeção. Ela não chama o serviço de Lançamentos. Enquanto houver eventos pendentes (na outbox, na fila ou em aplicação), a consulta pode refletir a última projeção consistente. A defasagem é medida no QA4 (p95 de até 5 s).
- **Disponibilidade (QA1):** com a Consolidação parada, o registro e a listagem de Lançamentos continuam. A consulta informa a indisponibilidade.

## Critérios de aceite

| ID | Comportamento | Critério | Teste previsto |
|---|---|---|---|
| M1 | Crédito e débito | Crédito soma e débito subtrai no movimento da data de referência | `creditoEDebitoAlteramOMovimentoDaData` |
| M2 | Dia sem movimento | Data sem lançamentos retorna zero nos três campos (RF7) | `diaSemMovimentoRetornaZero` |
| M3 | Retroativo | Um lançamento de ontem altera só o movimento de ontem, sem efeito sobre hoje (QA6) | `retroativoAlteraSoADataAfetada` |
| M4 | Consulta por data | Retorna créditos, débitos e movimento líquido em centavos | `consultaPorDataRetornaTresCampos` |
| M5 | Consulta por intervalo | Um item por data, em ordem crescente, incluindo as datas sem movimento | `intervaloIncluiDiasSemMovimento` |
| M6 | Limite de 366 dias | 366 dias são aceitos. 367 recebe `400` com `periodo-invalido` | `intervaloDe366DiasEAceito`, `intervaloDe367DiasRecebe400` |
| M7 | Período invertido | `inicio` posterior a `fim` recebe `400` com `periodo-invalido` | `periodoInvertidoRecebe400` |
| M8 | Reentrega | O mesmo evento consumido de novo não altera o valor (RNF6) | `reentregaDoMesmoEventoNaoAlteraOValor` |
| M9 | Confirmação depois do commit | Falha antes do commit não aplica nada nem confirma a mensagem. Esgotadas as três tentativas, a mensagem vai para a DLQ, e o reenvio com o mesmo `id` aplica o evento uma única vez | `falhaAntesDoCommitVaiParaDlqEReenvioComOMesmoIdAplicaUmaVez` |
| M12 | Contrato desconhecido | Versão ou tipo desconhecidos não alteram a projeção e seguem para a DLQ | `versaoOuTipoDesconhecidosVaoParaDlqSemEfeito` |
| M10 | Consulta sem Lançamentos | A consulta responde sem chamar o serviço de Lançamentos | `consultaNaoChamaLancamentos` |
| M11 | Credencial | Sem credencial recebe `401`. Credencial sem permissão recebe `403`. `operador` e `consulta` leem | `semCredencialRecebe401`, `contaSemPermissaoRecebe403` |

O aceite da primeira fatia, que une registro, mensageria e consulta, está na [spec 05](../05-mensageria/spec.md) e no [plano da primeira fatia](../../docs/02-solucao/03-plano-primeira-fatia.md).

## Testes

Os testes são de integração, com PostgreSQL real e RabbitMQ real (Testcontainers). O consumidor é acionado pela fila, e não por chamada direta. Os testes de M1 a M7, M10 e M11 estão em `MovimentoDiarioTest`. Os testes de efeito único (M8, M9 e M12) validam o consumo pela fila, na classe `ConsumoMovimentacoesTest`. O teste de intervalo das retentativas usa 100 ms para não esperar os 5 s e 15 s reais. Os valores de produção estão no `application.yml`.

## Limites conhecidos

| # | Limite | Motivo | Gatilho para revisar |
|---|---|---|---|
| L1 | O limite de 366 dias é suposição | Protege a leitura do histórico. Não vem de requisito | Pedido de consulta com período maior |
| L2 | A projeção pode estar defasada enquanto houver eventos pendentes | Consistência eventual, aceita pelo QA4 | Medição do QA4 acima de 5 s no p95 |
| L3 | Sem cache de consulta | Só se o QA3 mostrar gargalo | Resultado do QA3 |
