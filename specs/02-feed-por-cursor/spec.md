# Especificação 02: feed por cursor de movimentações

> **Estado: alternativa validada, não adotada.** O feed por cursor foi executado localmente e não é o canal do MVP. A decisão é RabbitMQ no MVP1 e Pub/Sub no MVP2, conforme a [ADR2](../../docs/03-decisoes/adr/adr2-canal-de-entrega.md) e a [spec 05](../05-mensageria/spec.md). Esta spec fica como registro da alternativa e não deve ser implementada.

**Status:** alternativa validada e removida do código no passo 5 do MVP1. Registro histórico, sem implementação.
**Referências:** ADR2 (feed por cursor) e a seção de rotas internas da arquitetura-alvo; RF5 — refletir lançamentos no saldo e RNF6 (efeito único, reconstruído pelo consumidor); RNF9 — autenticação e exposição restrita e a seção Segurança no consumo da arquitetura-alvo
**Contrato:** `openapi.yaml`, nesta mesma pasta

## Escopo

Este incremento entrega, no serviço de Lançamentos, o canal de leitura que o Saldo diário usará para atualizar a projeção:

- uma posição sequencial atribuída a cada evento da outbox, na mesma transação que grava o lançamento;
- a rota interna `GET /api/interna/v1/lancamentos/feed`, com cursor `apos` e limite;
- a credencial própria do Saldo diário, única com acesso ao feed.

Fica fora deste incremento: o consumidor e a projeção do Saldo diário (serviço próprio, com banco próprio), a rota de recorte (`/recorte`, ADR3 — projeção e reconstrução), o atualizador e a verificação QA2 — recuperação do saldo diário de reentrega. Sem o consumidor, o QA2 não pode ser executado.

## Posição do feed

Uma tabela de contador guarda a última posição atribuída. Cada registro lê e incrementa esse contador com `SELECT ... FOR UPDATE` dentro da mesma transação que grava a chave de idempotência, o lançamento e o evento da outbox. A linha fica bloqueada até o commit ou rollback. Assim, uma posição posterior espera o desfecho da anterior, e nenhuma posição fica invisível atrás de um cursor já avançado.

O contador é único para o estabelecimento do MVP. A posição é um `BIGINT` e não é reaproveitada se a transação for desfeita, porque o incremento também é desfeito.

## Comportamentos e critérios de aceite

| ID | Comportamento | Critério de aceite | Teste previsto |
|---|---|---|---|
| CF1 | Posição na gravação | Cada evento da outbox recebe uma posição, crescente, na mesma transação do lançamento | `registroAtribuiPosicaoCrescenteNaMesmaTransacao` |
| CF2 | Desfazer não deixa lacuna | Se a transação falha, nenhum evento e nenhuma posição ficam gravados | `falhaNaOutboxNaoDeixaPosicaoGravada` |
| CF3 | Ordem sem invisíveis | Enquanto um registro com posição N não confirma, o feed não expõe posições maiores que N | `posicaoPosteriorEsperaCommitDaAnterior` |
| CF4 | Leitura a partir do cursor | `apos=0` retorna os eventos desde o início, em ordem crescente de posição, até `limite` | `feedRetornaDoCursorEmOrdem` |
| CF5 | Lista vazia | Sem posições posteriores a `apos`, retorna `200` com lista vazia | `feedVazioQuandoNaoHaNovidades` |
| CF6 | Limite | `limite` ausente usa 100. Valor fora de 1 a 500 recebe `400` | `limiteForaDoIntervaloRecebe400` |
| CF7 | Campos do item | Cada item traz posição, identificador do evento, identificador do lançamento, tipo, valor em centavos, data de referência e instante de registro em UTC | `feedTrazCamposDoContrato` |
| CF8 | Credencial do Saldo diário | Somente a conta `saldo` acessa o feed. Operador e consulta recebem `403`. Sem credencial, `401` | `somenteContaSaldoAcessaFeed` |

## Regras

- A posição é o único cursor do feed. O identificador do evento da outbox continua sendo a chave de efeito único no consumidor (RNF6).
- O feed não altera dados. A leitura é feita sem bloqueios.
- O consumidor deve processar em ordem de posição e registrar o cursor junto com a aplicação do evento. Essa regra fica para o incremento do Saldo diário.

## Modelo de dados

Migração nova, `V3__cria_feed.sql`. A V2 já existe e não deve ser alterada.

- `contador_feed`: uma linha (`id` fixo em 1) com `ultima_posicao BIGINT`, inicializada em zero.
- `evento_outbox`: nova coluna `posicao BIGINT NOT NULL UNIQUE`. As linhas já existentes recebem posições por atribuição única na migração, em ordem de `criado_em`.

A V3 altera a tabela `evento_outbox` e preenche `posicao` nas linhas existentes. Isso ainda não foi testado numa base com lançamentos gravados pela V2. Até essa verificação, a recomendação para o ambiente local é recriar a base com `docker compose down -v`, como no README. Nenhum outro ambiente deve receber a V3 sem essa verificação.

## Segurança

- Uma nova conta `saldo`, com role `SALDO`, exclusiva do ambiente local. A senha vem de `caixa.seguranca.saldo-senha`, com valor padrão apenas para o ambiente local.
- A regra `GET /api/interna/v1/lancamentos/feed` exige `SALDO`. As demais rotas internas de Lançamentos continuam sem uso neste incremento.
- A borda Nginx já recusa `/api/interna`, conforme o QA8 — exposição das rotas.

## Decisões

1. **Limite máximo do feed:** 500, com padrão 100. Aprovado.
2. **Conta `saldo` no MVP local:** criada já neste incremento, com senha padrão local. Aprovado.
3. **Migração das posições existentes:** posições atribuídas às linhas da outbox já gravadas, em ordem de `criado_em`. Aprovado.

## Limites conhecidos

| # | Limite | Por que foi aceito | Gatilho para revisar |
|---|---|---|---|
| L1 | A posição é um contador global, e cada gravação trava essa linha | Garante a ordem sem complexidade extra para um estabelecimento. É o mesmo limite L2 da spec 03 | Vazão de gravações abaixo da meta de 50 lançamentos por segundo, ou surgir mais de um estabelecimento |
| L2 | O feed não tem partição por estabelecimento | Escopo do MVP, com um único estabelecimento (mesmo limite L4 da spec 03) | Entrada de um segundo comerciante, que exige o estabelecimento no cursor e nas chaves |
| L3 | A conta `saldo` e a de operação ficam em memória, com senha por variável de ambiente e sem TLS | Ambiente local apenas | Qualquer implantação fora da máquina de desenvolvimento |

## Histórico

- Rascunho inicial para validação antes da implementação.
- Decisões confirmadas. Implementação e testes concluídos. Contrato `openapi.yaml` produzido.
- Nota sobre `down -v` revisada: a recriação da base passou a ser recomendação, não exigência, até a V3 ser testada sobre dados da V2 (ver Modelo de dados).
