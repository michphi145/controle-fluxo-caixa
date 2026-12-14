# Handoff: Controle de Caixa (estado em 09/12/2026)

Arquivo de continuidade. Atualize-o quando algo mudar.

## Regras combinadas com o usuário

- Respostas e comandos em português. Comandos no PowerShell, em blocos só com comando.
- Nada é commitado nem enviado ao git sem pedido explícito. O projeto ainda não é um repositório git.
- O usuário roda tudo localmente, em Windows. A sandbox não acessa o Maven Central, então código novo não é compilado aqui.
- O painel não executa comandos no computador. Para subir serviços, usar roteiro local (script ou comandos).

## Ambiente local (Windows)

- Projeto: `C:\Projetos\fluxo-caixa (4)\fluxo-caixa`
- Maven: `C:\Tools\apache-maven-3.9.9\bin\mvn.cmd`
- JDK 21: `C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot`
- Docker Desktop 4.102.0 (Engine 29.10.1)
- Compose sobe: `postgres-lancamentos` (127.0.0.1:5432) e `nginx-borda` (127.0.0.1:8081)
- Aplicação: `cd servicos\lancamentos` e depois `& "C:\Tools\apache-maven-3.9.9\bin\mvn.cmd" spring-boot:run` (porta 8080, loopback)
- Contas locais: `operador` / `operador-local`, `consulta` / `consulta-local`, `saldo` / `saldo-local` (a conta saldo só existe após o incremento 02)

## Incrementos

### Incremento 01: lançamentos (concluído e testado)
- POST e GET de lançamentos, idempotência por estabelecimento, janela D−1 a D, outbox transacional, roles operador e consulta.
- `mvn test`: 14 testes passando. Testcontainers 1.21.4 (exigido pelo Docker 29).
- Execução manual: 201, repetição devolve o original, mesma chave com conteúdo diferente dá 422, consulta POST dá 403.
- Observação não resolvida: a primeira listagem da consulta deu 403 com a senha aceita. Depois de reiniciar a aplicação com o banco recriado, deu 200. A causa não foi isolada.

### Incremento 02: feed por cursor (código escrito, NÃO compilado nem testado)
- Arquivos: `V3__cria_feed.sql`, `FeedRepository`, `FeedController`, `ItemFeed`, `ItemFeedResponse`, `ParametroInvalidoException`, `FeedTest` (11 testes), alterações em `LancamentoService`, `EventoOutboxRepository`, `EventoOutbox`, `SegurancaConfig`, `TratadorDeErros`, `application.yml`.
- Decisões aprovadas: limite máximo 500 (padrão 100), conta `saldo` já neste incremento, posições para eventos existentes por `criado_em, id`.
- Pendente: rodar `mvn test` (esperado 25 testes). Se a base local já tiver a V2, rodar `docker compose down -v` antes.
- Pendente: `openapi.yaml` da spec 02 e atualização do README.
- Especificação em `specs/02-feed-por-cursor/spec.md`, status rascunho.
- Não inclui o consumidor do Saldo diário, a projeção, a rota de recorte nem o atualizador.

## Verificações da borda (Nginx, porta 8081)

Executadas e comprovadas:
- Listagem com consulta: 200
- Sem credencial: 401
- Consulta tentando registrar: 403, e a listagem depois não tem o lançamento
- `/actuator/health`: 403
- `/api/interna/...`: 403

Pendentes:
- QA2 (reentrega da outbox): depende do consumidor do Saldo diário
- QA8 parte 3 (acesso do Saldo diário pela rede interna)
- QA1 (falha e recuperação do saldo) e QA7 (alerta de atualização atrasada): dependem do Saldo diário e do atualizador. O plano do alerta é `plano-verificacao-alerta-de-saldo.md`, que foi referenciado mas não está no projeto.

## Documentos

- `04-resultados-dos-testes.md`: registro de evidências. Atualizado com o incremento 01 e com as verificações da borda. Os demais itens seguem "Aguardando execução".
- `docs/02-requisitos.md` e `docs/03-arquitetura-alvo.md`: versões consolidadas, usadas como fonte.
- `docs/01-dominios-e-capacidades.md`: ainda com numeração antiga. Falta a versão consolidada, que não foi enviada.
- `specs/01-lancamentos/`: spec, openapi e cenários CA1 a CA12, todos mapeados em testes.

## Decisões de demonstração (não são regras de produto)

- **Borda oculta `WWW-Authenticate` na listagem** (`proxy_hide_header WWW-Authenticate;` em `/api/v1/lancamentos`). Motivo: sem isso, o navegador abre o diálogo de login durante o cenário 2 do painel e o tempo de resposta fica inflado (3 s). A API continua respondendo 401. O RFC 7235 recomenda o cabeçalho em respostas 401; remover a linha se a borda precisar seguir o RFC à risca.
- **Rota não mapeada responde 403, não 404.** Confirmado com `curl` em 09/12/2026 com a conta consulta: `GET /api/v1/lancamentos/item-inexistente` retorna 403. A regra `anyRequest().denyAll()` de `SegurancaConfig` barra a rota antes do 404 do Spring. O cenário 7 do painel espera 403 exato.
- **Painel envia o período na listagem** (`inicio` = ontem, `fim` = hoje, fuso de São Paulo). A listagem exige os dois parâmetros, e o painel sem eles recebia 400.

## Painel de demonstração (`painel\index.html`)

- Servido pelo Nginx em `http://127.0.0.1:8081/painel/` (volume em `docker-compose.yml`, `location /painel/` em `nginx.conf`).
- Três abas: demonstração ao vivo (9 cenários), relatório dos testes (lê os XMLs do Surefire) e teste de carga preliminar.
- Pílulas "Serviço no ar" (Nginx) e "API respondendo" (401 sem credencial) verificadas a cada 30 s. Abrir como arquivo local mostra indisponível, de propósito.
- Design atual: versão completa enviada pelo usuário (`71ff7966-index__1_.html`), instalada.
- Versões anteriores de backup em `/home/claude/painel-*.html`.

Pendências do painel:
- Decidir o nome da aba de carga. Hoje "Teste de carga (QA3 / 50 RPS)" conflita com o texto "Não é o QA3". Sugestão: "Teste de carga preliminar".
- Cenários de carga planejados, ainda não implementados:
  1. 50 requisições por segundo de consulta (GET)
  2. 50 lançamentos por segundo de registro (POST, conta operador, chave única, data de hoje)
  3. Os dois juntos
  O usuário precisa confirmar se "50 lançamentos" é por segundo ou total. A proposta é por segundo, por 30 s, com contagem máxima para limitar o tamanho do banco.
- Estimativa de espaço: cerca de 1 a 2 MB para 1.500 lançamentos, com base total de 10 a 12 MB. Medir com `pg_database_size`.
- Script `iniciar-servico.ps1` (proposto, não escrito): sobe compose e aplicação e espera a API responder.

## Próximos passos sugeridos

1. Rodar `mvn test` no incremento 02 e enviar a saída de qualquer falha.
2. Decidir o nome da aba de carga e confirmar o sentido de "50 lançamentos".
3. Implementar os três cenários de carga com contagem máxima.
4. Escrever o `openapi.yaml` da spec 02 e atualizar o README.
5. Quando o Saldo diário existir: consumidor idempotente, projeção, QA2 com teste de reentrega, QA1 e QA7.
6. Commit e push só quando o usuário pedir.
