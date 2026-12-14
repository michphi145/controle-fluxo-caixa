# Especificação 03: Saldo diário (consumidor, projeção e consulta)

**Status:** implementado no serviço `saldo-diario`, aguardando `mvn clean test` local. As decisões abaixo foram implementadas como propostas e precisam de confirmação.
**Referências:** ADR1 (separação entre registro e saldo), ADR2 (feed por cursor, escolhido), ADR3 (reconstrução, fora deste incremento); RF5, RF8, RF12, RNF1, RNF5, RNF6; QA1 (parcial), QA4, QA8 (parte 3); DC1 e DC4; decisões P3 e P5 do 02-requisitos
**Contrato:** `openapi.yaml`, nesta mesma pasta
**Serviço:** `servicos/saldo-diario`, com banco próprio (`saldo`), na porta 8082 do loopback

## Escopo

Este incremento entrega o serviço de Saldo diário com:

- um atualizador que lê o feed de Lançamentos pelo cursor (`GET /api/interna/v1/lancamentos/feed`), em ordem de posição;
- a aplicação de cada movimentação em uma única transação, com o cursor e o registro do evento processado (efeito único, RNF6);
- uma pausa operacional do atualizador, pela flag `pausado` da tabela `controle_atualizador`;
- a consulta do saldo por data e por intervalo (RF8 e RF12).

Fica fora deste incremento:

- a reconstrução e a rota de recorte (ADR3 e QA2 completo), porque depende de `GET /api/interna/v1/lancamentos/recorte`, ainda não implementada;
- o alerta de atualização atrasada (QA7), cujo plano `plano-verificacao-alerta-de-saldo.md` ainda não foi recebido;
- o estorno, que ainda não existe em Lançamentos;
- o canal RabbitMQ (ADR2 em comparação; o feed foi escolhido);
- o cache de consulta (só se a medição de carga mostrar gargalo).

Os cenários 8 e 9 do painel passam a depender deste incremento. A integração com o painel fica para a etapa seguinte.

## Modelo de dados

Migração `V1__cria_projecao.sql`, no banco `saldo`.

- `projecao_diaria`: uma linha por data com movimentação. Guarda `data` (chave), `creditos_centavos` e `debitos_centavos`, ambos `BIGINT` sem negativos.
- `eventos_processados`: `evento_id UUID` (chave), `posicao BIGINT` e `aplicado_em TIMESTAMPTZ`. Protege contra reentrega.
- `cursor_feed`: uma linha (`id` fixo em 1) com `ultima_posicao BIGINT`, iniciada em zero. É o último ponto confirmado do feed.
- `controle_atualizador`: `chave VARCHAR(40)` (chave `saldo_diario`) e `pausado BOOLEAN`, iniciada em `false`.

### Decisão de modelagem: abertura e fechamento são derivados

O 03 descreve a projeção como guardando abertura, créditos, débitos e fechamento por data. Este incremento guarda apenas créditos e débitos por data, e calcula abertura e fechamento na leitura:

- a abertura de uma data é a soma de créditos menos débitos de todas as datas anteriores;
- o fechamento é a abertura mais o movimento da própria data;
- um dia sem movimentação herda a abertura do dia anterior e não tem linha na tabela.

A razão é o RF9 e a regra de retroatividade: um lançamento com data passada muda o fechamento de todos os dias seguintes. Guardar o fechamento exigiria recalcular a cadeia a cada movimentação retroativa. Com o movimento por data, a aplicação é um único incremento e a leitura sempre sai correta. O custo é a leitura somar o histórico anterior ao intervalo, o que deve ser medido no QA3 antes de qualquer cache. **Esta decisão precisa de aprovação.**

## Comportamentos e critérios de aceite

| ID | Comportamento | Critério de aceite | Teste previsto |
|---|---|---|---|
| S1 | Aplicação de crédito e débito | Crédito soma e débito subtrai no movimento da data de referência | `creditoEDebitoAlteramOMovimentoDaData` |
| S2 | Reentrega sem efeito | Um evento já processado não altera o saldo, mesmo que chegue de novo | `reentregaDoMesmoEventoPreservaOSaldo` |
| S3 | Ordem e cursor | O cursor avança para a posição aplicada, na mesma transação do efeito | `cursorAvancaJuntoComOEfeito` |
| S4 | Retroativo recalcula a cadeia | Um lançamento em data passada altera a abertura e o fechamento dos dias seguintes, sem reescrita de linhas | `retroativoAlteraFechamentosSeguintes` |
| S5 | Abertura inicial zero | Sem histórico anterior, a abertura da primeira data é zero (P3) | `aberturaInicialEZero` |
| S6 | Consulta por data | `GET /api/v1/saldos-diarios/{data}` retorna abertura, créditos, débitos e fechamento | `consultaPorDataRetornaOsQuatroCampos` |
| S7 | Consulta por intervalo | `GET /api/v1/saldos-diarios?inicio&fim` retorna um item por data, incluindo dias sem movimento | `intervaloIncluiDiasSemMovimento` |
| S8 | Período inválido | `inicio` posterior a `fim` recebe `400` com `periodo-invalido`. Intervalo acima de 366 dias recebe `400` | `periodoInvalidoRecebe400` |
| S9 | Falha e retomada | Com falha injetada em um evento, o cursor não passa dele. Ao remover a falha, o consumo retoma e aplica o evento uma única vez | `falhaNaoAvancaCursorEFalhaRetomada` |
| S10 | Pausa do atualizador | Com `pausado = true`, nenhum ciclo lê o feed. Ao voltar para `false`, o consumo retoma | `pausaImpedeLeituraDoFeed` |
| S11 | Credencial | Sem credencial recebe `401`. Consulta lê. Registro e outras rotas recebem `403` | `consultaExigeCredencialValida` |
| S12 | Feed vazio | Com feed vazio, o ciclo termina sem alterar nada e a próxima leitura ocorre após 1 segundo | `feedVazioNaoAlteraSaldo` |

## Regras

- O atualizador processa em ordem de posição. Ao falhar um evento, interrompe o ciclo e não avança o cursor. As posições seguintes não são aplicadas antes dele (CF3 da spec 02).
- A chave de efeito único é o `eventoId` da outbox, estável em todas as tentativas (RNF6).
- A camada anticorrupção traduz o item do feed para o modelo próprio de Saldo. Um `tipo` desconhecido interrompe o ciclo e não é ignorado. O estorno, quando existir, exige uma nova versão do contrato.
- A pausa é lida antes de cada ciclo. Na transição para pausado, o atualizador registra `atualizador_pausado` no log estruturado, com a chave `saldo_diario` e o horário em UTC.
- A consulta usa apenas a projeção de movimentos. Ela não chama Lançamentos. Assim, a consulta segue disponível enquanto o atualizador ou o feed estiverem parados (RNF1).

## Segurança

- Contas `operador` e `consulta`, com as mesmas senhas do serviço de Lançamentos (`OPERADOR_SENHA` e `CONSULTA_SENHA`). Ambas consultam o saldo, e somente elas.
- O Saldo diário chama o feed com a conta `saldo`, configurada por `SALDO_SENHA` (spec 02).
- A borda Nginx continua recusando `/api/interna` e `/actuator` (QA8).

## Testes de integração

Os testes sobem um PostgreSQL com Testcontainers. O feed é simulado por um servidor HTTP da própria JDK, para que o teste não dependa do serviço de Lançamentos. O atualizador agendado é desligado nos testes, e cada ciclo é chamado diretamente.

## Decisões a confirmar (implementadas como propostas)

1. **Projeção por movimento, com abertura e fechamento derivados.** Descrita acima.
2. **Janela máxima de consulta por intervalo:** 366 dias. É uma suposição para proteger a leitura do histórico.
3. **Intervalo de espera com feed vazio:** 1 segundo, como na spec do 03 (QA4).
4. **Injeção de falha para S9:** propriedade `caixa.saldo.falha-evento-id`, usada somente em teste e no roteiro de demonstração.

## Histórico

- Rascunho inicial, a partir do 03 e do 02-requisitos. Aguardando aprovação das decisões acima.
