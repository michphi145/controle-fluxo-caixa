# Especificação 01: registro e listagem de lançamentos

**Status:** pronta para implementação
**Referências:** RF1, RF2, RF3, RF11, RF13, RNF4, RNF6, RNF9, DC2, QA9 e a seção Segurança no consumo do 03
**Contrato:** `openapi.yaml`, nesta mesma pasta

## Escopo

Este incremento entrega o `POST` e o `GET` de lançamentos, a idempotência do registro, o controle de acesso do MVP local e a exportação do período em CSV (`GET /api/v1/lancamentos/exportacao.csv`, RF13). A exportação traz, para cada data, uma linha `consolidado` com os totais, seguida das linhas `detalhe` dos lançamentos, todas geradas a partir do mesmo conjunto de registros.

Fica fora deste incremento: estorno (RF4, RN2), canal de eventos (ADR2 do 03), projeção do saldo diário (RF6 a RF8), reconstrução (ADR3 do 03), TLS no ambiente local e JWT (evolução prevista no 03).

## Comportamentos e critérios de aceite

Os testes são de integração, com PostgreSQL real e o relógio controlado.

| ID | Comportamento | Critério de aceite | Teste |
|---|---|---|---|
| CA1 | Registrar crédito ou débito (RF1, RF2) | `201` com `id`, `tipo`, `descricao`, `valorCentavos`, `dataReferencia` e `registradoEm` | `registraLancamentoEOutboxENaChaveNaMesmaTransacao` |
| CA2 | Confirmar só depois da gravação (RNF4) | O `201` só sai depois do commit da transação que grava a chave, o lançamento e o evento da outbox. Se a outbox falha, nenhuma das três tabelas guarda linha | `falhaNaOutboxDesfazLancamentoEChave` |
| CA3 | Chave obrigatória | Ausente, em branco ou com mais de 128 caracteres: `400` | `chaveAusenteOuEmBrancoRecebe400` |
| CA4 | Repetição idêntica (RNF6) | Mesmo estabelecimento, mesma chave e mesmo conteúdo: `201` com o corpo original, sem novo lançamento | `mesmaChaveMesmoConteudoDevolveAOriginal` |
| CA5 | Repetição com conteúdo diferente (RNF6) | `422` com tipo `urn:caixa:problema:conflito-de-idempotencia`, sem alteração no banco | `mesmaChaveConteudoDiferenteRecusa` |
| CA6 | Repetição depois da janela | A resposta original continua sendo devolvida, mesmo que a data já esteja fora da janela | `repeticaoAposJanelaDevolveOriginal` |
| CA7 | Pedidos simultâneos | Dois pedidos com a mesma chave e o mesmo conteúdo geram um lançamento, um evento e a mesma resposta | `pedidosSimultaneosComMesmaChaveGeramUmLancamento` |
| CA8 | Exportação do período (RF13, QA9) | `200` com `text/csv`, separador ponto e vírgula e cabeçalho `tipo_registro;data_referencia;id_lancamento;tipo_lancamento;descricao;valor_centavos;creditos_centavos;debitos_centavos;movimento_liquido_centavos`. Uma linha `consolidado` por data do período, com zero para datas sem movimento, e as linhas `detalhe` do mesmo conjunto | `totaisSaoASomaDosDetalhesEDiasSemMovimentoFicamZerados`, `consolidadoEhIgualAosDetalhesDoMesmoConjunto`, `periodoSemRegistrosTemUmaLinhaConsolidadaPorDia` |
| CA9 | Período inválido e acesso à exportação | `inicio` posterior a `fim`: `400`. Sem credencial: `401`. Conta sem permissão de leitura: `403` | Sem teste automatizado. Fica para a rodada de verificação do ensaio |
| CA8 | Janela de datas (DC2) | Aceita de D−1 a D, pelo calendário de São Paulo. D−2 e datas futuras recebem `422` com tipo `urn:caixa:problema:data-fora-da-janela` | `janelaAceitaOntemERecusaAnteontemEFuturo` |
| CA9 | Listar por período (RF3) | `200` com os lançamentos entre `inicio` e `fim`, inclusive, ordenados por `registradoEm` e, em caso de empate, por `id`. Vale para a conta `operador` | `operadorRegistraELista` |
| CA10 | Permissões (RF11, RNF9) | Sem credencial ou com senha inválida: `401`. Conta `consulta`: lista com `200` e recebe `403` ao registrar, mesmo com a chave informada | `semCredencialRecebe401`, `senhaInvalidaRecebe401`, `contaDeConsultaListaMasNaoRegistra` |
| CA11 | Validar o período | `inicio` posterior a `fim` recebe `400` com tipo `urn:caixa:problema:periodo-invalido`. Parâmetro ausente ou mal formado recebe `400` do framework | `periodoComInicioPosteriorAFimRecebe400` |
| CA12 | Chave por estabelecimento | Duas contas do mesmo estabelecimento que usam a mesma chave com o mesmo conteúdo não criam dois lançamentos | `chaveEhPorEstabelecimentoNaoPorConta` |

## Regras de idempotência

- A chave é escopada pelo estabelecimento, que no MVP é único e vem de `caixa.estabelecimento`. A conta autenticada fica registrada para auditoria, mas não entra na unicidade. Assim, uma retentativa feita por outro operador do mesmo estabelecimento não duplica o registro.
- A chave tem até 128 caracteres.
- O conteúdo comparado é `tipo`, `valorCentavos`, `dataReferencia` e `descricao`. A comparação usa um SHA-256 desse conteúdo em forma canônica.
- O `registradoEm` é truncado para microssegundos antes da primeira resposta, que é a precisão do PostgreSQL. Assim, a primeira resposta e a repetição têm o mesmo corpo.
- A verificação da chave acontece antes da janela de datas. Por isso uma repetição não é recusada pela data.
- Se dois pedidos com a mesma chave chegam juntos, a chave única no banco deixa passar apenas um. O outro recebe a resposta do primeiro, ou `422` se o conteúdo for diferente.

## Modelo de dados

- `lancamento`: criada na V1. Só recebe inserções (RNF11).
- `evento_outbox`: criada na V1. Uma linha por lançamento.
- `idempotencia`: criada na V2. Chave primária `(estabelecimento, chave)`, com `conta` para auditoria, `hash_requisicao` com 64 caracteres, `lancamento_id` com chave estrangeira adiada para o commit, e `criado_em`.

A chave estrangeira adiada permite gravar a chave de idempotência antes do lançamento, na mesma transação, sem violar a ordem de inserção.

## Persistência

O acesso ao banco usa JdbcTemplate com SQL explícito. Não há JPA neste incremento.

## Relógio

O serviço recebe um `Clock`. O código de produção usa o relógio do sistema. Os testes usam um relógio controlado, fixado em 2026-12-09 às 12h de São Paulo.

## Decisões fechadas

- **Janela de datas:** D−1 a D, pelo calendário de São Paulo. A DC2 do documento 02 foi ajustada para esse intervalo.
- **Escopo da chave:** estabelecimento, com a conta apenas para auditoria.

## Fora desta especificação

- Estorno e a regra de datas do RF4 (próximo incremento).
- Feed por cursor, projeção do saldo diário e reconstrução.
- TLS no ambiente local e JWT (evolução prevista no 03).
- Isolamento por comerciante, que só é exigido se o produto atender mais de um comerciante (RF11 e RNF9).

## Histórico

- A janela foi D−89 a D no documento 02 e no código anterior. Depois, foi fechada em D−1 a D, por decisão do responsável pelo caso.
- A persistência usa JdbcTemplate, escolha de implementação sem ADR no 03 consolidado. Não há JPA.
- A chave de idempotência nasceu com escopo por estabelecimento. A versão intermediária, com escopo por conta, nunca saiu do ambiente de desenvolvimento, e por isso a regra ficou na V2, sem migração de correção.
