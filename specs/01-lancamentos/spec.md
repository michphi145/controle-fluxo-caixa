# Especificação 01: registro e listagem de lançamentos

**Status:** pronta para implementação
**Referências:** RF1 — registrar crédito, RF2 — registrar débito, RF3 — listar lançamentos, RF11 — autenticação e autorização, RNF4 — confirmação após gravação durável, RNF6 — idempotência, RNF9 — autenticação e exposição restrita, DC2 — janela de D−1 a D e a seção Segurança no consumo da arquitetura-alvo
**Contrato:** `openapi.yaml`, nesta mesma pasta

## Escopo

Este incremento entrega o `POST` e o `GET` de lançamentos, a idempotência do registro e o controle de acesso do MVP local.

Fica fora deste incremento: estorno (RF4 — estorno, RN2 — um único estorno integral por lançamento), canal de eventos (ADR2 — canal de entrega, RabbitMQ; spec 05), projeção do saldo diário (RF6 a RF8 — apuração e consultas do saldo), reconstrução (ADR3 — projeção e reconstrução da arquitetura-alvo), TLS no ambiente local e JWT (evolução prevista na arquitetura-alvo).

## Comportamentos e critérios de aceite

Os testes são de integração, com PostgreSQL real e o relógio controlado.

| ID | Comportamento | Critério de aceite | Teste |
|---|---|---|---|
| CA1 | Registrar crédito ou débito (RF1, RF2) | `201` com `id`, `tipo`, `descricao`, `valorCentavos`, `dataReferencia`, `registradoEm` e `registradoPor` (conta autenticada que registrou) | `registraLancamentoEOutboxENaChaveNaMesmaTransacao` |
| CA2 | Confirmar só depois da gravação (RNF4) | O `201` só sai depois do commit da transação que grava a chave, o lançamento e o evento da outbox. Se a outbox falha, nenhuma das três tabelas guarda linha | `falhaNaOutboxDesfazLancamentoEChave` |
| CA3 | Chave obrigatória | Ausente, em branco ou com mais de 128 caracteres: `400` | `chaveAusenteOuEmBrancoRecebe400` |
| CA4 | Repetição idêntica (RNF6) | Mesmo estabelecimento, mesma chave e mesmo conteúdo: `201` com o corpo original, sem novo lançamento | `mesmaChaveMesmoConteudoDevolveAOriginal` |
| CA5 | Repetição com conteúdo diferente (RNF6) | `422` com tipo `urn:caixa:problema:conflito-de-idempotencia`, sem alteração no banco | `mesmaChaveConteudoDiferenteRecusa` |
| CA6 | Repetição depois da janela | A resposta original continua sendo devolvida, mesmo que a data já esteja fora da janela | `repeticaoAposJanelaDevolveOriginal` |
| CA7 | Pedidos simultâneos | Dois pedidos com a mesma chave e o mesmo conteúdo geram um lançamento, um evento e a mesma resposta | `pedidosSimultaneosComMesmaChaveGeramUmLancamento` |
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

- `lancamento`: criada na V1. Só recebe inserções (RNF11 — imutabilidade e rastreio dos lançamentos).
- `evento_outbox`: criada na V1. Uma linha por lançamento.
- `idempotencia`: criada na V2. Chave primária `(estabelecimento, chave)`, com `conta` para auditoria, exposta na resposta e na listagem como `registradoPor`, `hash_requisicao` com 64 caracteres, `lancamento_id` com chave estrangeira adiada para o commit, e `criado_em`.

A chave estrangeira adiada permite gravar a chave de idempotência antes do lançamento, na mesma transação, sem violar a ordem de inserção.

## Persistência

O acesso ao banco usa JdbcTemplate com SQL explícito. Não há JPA neste incremento.

## Relógio

O serviço recebe um `Clock`. O código de produção usa o relógio do sistema. Os testes usam um relógio controlado, fixado em 09/12/2026 às 12h de São Paulo.

## Decisões fechadas

- **Janela de datas:** D−1 a D, pelo calendário de São Paulo. A DC2 do documento 02 foi ajustada para esse intervalo.
- **Escopo da chave:** estabelecimento, com a conta apenas para auditoria.

## Fora desta especificação

- Estorno e a regra de datas do RF4 (próximo incremento).
- Projeção do saldo diário (spec 03) e reconstrução (ADR3).
- TLS no ambiente local e JWT (evolução prevista na arquitetura-alvo).
- Isolamento por comerciante, que só é exigido se o produto atender mais de um comerciante (RF11 e RNF9).

## Limites conhecidos

| # | Limite | Por que foi aceito | Gatilho para revisar |
|---|---|---|---|
| L1 | A janela de datas é fixa em D−1 a D, sem configuração | Decisão do responsável pelo caso, que reduziu a janela de D−89 | Pedido de retroativo maior, ou a entrada do recálculo de saldo (RF9 — lançamento retroativo recalcula saldos), que depende da janela |
| L2 | A chave de idempotência usa `caixa.estabelecimento`, um valor único de configuração | Escopo do MVP. Trocar o valor depois exige tratar as chaves já gravadas | Entrada de um segundo comerciante (mesmo limite L4 da spec 03) |
| L3 | Não há estorno, e um lançamento não pode ser corrigido nem cancelado | Fora do escopo deste incremento | Início do incremento de estorno (RF4 e RN2) |
| L4 | A persistência usa JdbcTemplate, sem JPA, e a escolha não tem ADR | Acesso simples e SQL explícito para o MVP | Modelo de domínio com muitas relações, ou decisão de equipe por JPA. Nesse caso, registrar uma ADR antes |
| L5 | As contas são em memória, com senhas por variável de ambiente e sem TLS | Ambiente local apenas | Qualquer implantação fora da máquina de desenvolvimento |

## Histórico

- A janela foi D−89 a D no documento 02 e no código anterior. Depois, foi fechada em D−1 a D, por decisão do responsável pelo caso.
- A persistência usa JdbcTemplate, escolha de implementação sem ADR na arquitetura-alvo consolidada. Não há JPA.
- A chave de idempotência nasceu com escopo por estabelecimento. A versão intermediária, com escopo por conta, nunca saiu do ambiente de desenvolvimento, e por isso a regra ficou na V2, sem migração de correção.
