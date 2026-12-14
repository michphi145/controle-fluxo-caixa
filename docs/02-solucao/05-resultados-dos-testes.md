# 05. Resultados dos testes

**Descrição:** Consolida, por passo do plano de transição (MVP1), o que foi executado, com que versão, com que resultado e com que limitação. Os números das execuções oficiais estão nas pastas de evidência e devem ser conferidos nelas.

Responsável: Arquitetura
Status: vigente
Revisado em: 14/12/2026

## 1. Ambiente de execução

| Item | Versão |
|---|---|
| Java | 21 (Eclipse Temurin 21.0.13) |
| Spring Boot | 3.3.5 |
| PostgreSQL | 16 (`postgres:16-alpine`, via Testcontainers ou Compose) |
| RabbitMQ | 3.13, um nó |
| Docker Desktop | 4.102.0 (Engine 29.10.1) |
| Testcontainers | 1.21.4 (propriedade `testcontainers.version` no `pom.xml`) |
| k6 | v2.4.0 |
| Nginx | 1.27-alpine (borda em `127.0.0.1:8081`) |
| Sistema | Windows, fuso UTC-3 |

A versão 1.21.4 do Testcontainers foi necessária porque a versão anterior não negociava a API mínima do Docker 29 (1.40).

## 2. Resultado por passo do plano (MVP1)

| Passo | Entrega | Evidência | Status |
|---|---|---|---|
| 1. Base de Lançamentos | Registro, listagem, idempotência e permissões | `mvn clean package` em `servicos\lancamentos`: 26 testes, 0 falhas, `BUILD SUCCESS` (14/12/2026, após a inclusão de `registradoPor`). Os 26 testes são 4 de `ExportacaoCsvTest`, 14 de `LancamentosTest` e 8 de `PublicacaoTest`. A conta de consulta lista e recebe `403` ao registrar, sem criar linha. | **Aprovado** |
| 2. Outbox e RabbitMQ | Evento pendente com o broker parado; publicação ao retomar; falha antes do commit desfaz tudo | F1: débito de R$ 40,00, evento publicado após o retorno do broker, `tentativas = 3`. Teste `falhaNaOutboxDesfazLancamentoEChave` passou. | **Aprovado** |
| 3. Consolidação, DLQ e reenvio | Reentrega preserva o valor; falha persistente vai à DLQ; reenvio com o ID original aplica uma vez | F2: crédito de R$ 25,00. F3: reenvio com `ack_requeue_true`, movimento inalterado. F4: débito de R$ 10,00 foi para a DLQ; o primeiro reenvio usou routing key errada (`routed = False`); o reenvio com `lancamento.registrado` aplicou −4.500 centavos, e a DLQ manteve 1 mensagem como registro. | **Aprovado com ressalva**: o roteiro de reenvio deve usar a routing key correta desde o início |
| 4. Tela e CSV | Tela com falha parcial (QA1) e CSV consistente (QA9) | QA9: cinco linhas, `confere = True`. QA1: executado pela API, com a fila com 1 mensagem durante a indisponibilidade e líquido de 500 após a retomada. Tela não executada. | **Parcial**: CSV aprovado; tela sem execução |
| 5. Evidência local | Reprodução por outra pessoa, com comandos e limitações | Este documento. Não há execução por outra pessoa. | **Sem execução** |

## 3. Roteiro mínimo de falha e retomada (seção 3.1 do plano)

O roteiro pede crédito de R$ 100,00, parada apenas da Consolidação, débito de R$ 40,00 com `201`, retomada com saldo de R$ 60,00 e reentrega sem alteração.

- **Status:** sem execução com esses valores exatos. A F1 usa o débito de R$ 40,00, mas o crédito inicial e o saldo final dessa sequência precisam ser conferidos no README da F1 antes de marcar como aprovado.
- **Observação sobre a F3:** o log do Saldo não registra descarte de duplicata. A prova de efeito único é o movimento permanecer em −3.500 centavos depois do reenvio, com a mensagem consumida. A captura da fila foi feita depois do consumo, não durante a entrega.

## 4. Verificações de qualidade e segurança

| Item | Execução | Resultado | Status |
|---|---|---|---|
| Carga (QA3) | k6 de 5 minutos, 50 iterações por segundo. Líquido esperado da carga: 5.500 centavos | 14.905 de 14.966 consultas corretas (99,59%). p95 de 98,23 ms. 58 falhas HTTP (0,38%). 35 iterações descartadas, cuja causa não foi isolada. | **Aprovado com ressalva**: o critério de 14.250 é atendido, mas as 35 iterações descartadas e as 58 falhas HTTP precisam de investigação. Pelo RNF-03, iterações sem resposta contam como falha. |
| Latência de registro (QA4) | 50 amostras | p95 de 1.000 ms, contra a meta de 5.000 ms | **Aprovado** |
| Janela de datas (QA6) | Crédito de ontem e registros fora da janela | Crédito de R$ 100,00 com data de 13/12/2026 aceito com `201`, e o líquido de 13/12 foi de 0 para 10.000 centavos. Líquido de hoje preservado em −4.500. Registros com data de anteontem e de amanhã recebidos com `422`, `urn:caixa:problema:data-fora-da-janela` | **Aprovado** |
| Credenciais e rotas (QA8) | Pela borda Nginx | Listagem sem credencial: `401`. Com credencial: `200`. Saldo do dia com credencial: `200`. `/api/interna`: `403`. `/actuator/health`: `403`. | **Aprovado com desvio**: o `WWW-Authenticate` é ocultado pela borda, conforme registrado na ADR4. O critério foi revisado para remover o acesso interno da Consolidação, porque o feed por cursor não foi adotado. |
| Alerta de atualização atrasada (QA7) | Verificação do alerta | Não executado. O roteiro anterior descrevia o feed e o atualizador por webhook, que saíram do MVP1 pela ADR2. | **Sem execução**: o critério precisa ser redefinido para o MVP1 |
| Reentrega (QA2) | Reenvio do evento já aplicado | Coberto pela F3 (movimento inalterado) e pela F4 (reenvio corrigido aplicado uma vez) | **Aprovado** |

## 5. Limitações registradas

- A causa da falha de `403` na listagem da conta de consulta, observada uma vez antes de reiniciar a aplicação, não foi isolada.
- As 35 iterações descartadas e as 58 falhas HTTP do QA3 ainda não têm causa.
- A tela (QA1) não foi executada.
- O MVP1 usa um nó RabbitMQ e não tem replicação da fila. A indisponibilidade do nó é aceita nessa etapa (ADR2).
- A reconstrução da projeção (ADR3) está fora do MVP1 e não tem evidência.
- A reprodução por outra pessoa, passo 5 do plano, ainda não foi feita.

## 6. Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 09/12/2026 | Resultados do incremento 01 (registro e listagem), verificações de credencial pela API e pela borda, e planos de QA1, QA7 e QA8. | Arquitetura |
| 14/12/2026 | Consolidação por passo do plano de transição. Inclusão dos resultados da execução oficial (F1 a F4, QA3, QA4, QA6, QA8 e QA9). Seção QA7 marcada como sem execução, porque o roteiro anterior dependia do feed, que foi removido. | Arquitetura |
| 14/12/2026 | Contagem corrigida para 26 testes, conforme o build oficial. Acrescentadas as observações sobre a F3 e o crédito de ontem no QA6. | Arquitetura |
