# Ambiente do ensaio e da rodada local

Este documento reúne os ajustes de ambiente identificados no ensaio prévio de 13/12/2026, que devem ser seguidos na rodada oficial.

## Ajustes feitos durante o ensaio prévio (13/12/2026)

- O plugin `rabbitmq_management` não vem habilitado na imagem `rabbitmq:3.13-alpine` usada pelo `docker-compose.yml`. Ele foi habilitado manualmente com `docker compose exec rabbitmq rabbitmq-plugins enable rabbitmq_management`. A configuração sobrevive a `docker compose stop` e `start`, mas se perde se o container for recriado (`down` seguido de `up`). Para a rodada oficial, habilitar o plugin antes do reenvio, ou incluí-lo na imagem.
- O reenvio pela API de gerenciamento (`POST /api/exchanges/%2F/caixa.movimentacoes/publish`) depende desse plugin.
- O k6 não estava instalado. Foi instalado com `winget install k6 --source winget --accept-package-agreements --accept-source-agreements` (versão 2.4.0).

## Máquina do ensaio

- Docker Desktop com cerca de 2,9 GB de memória disponível. Durante a rodada de testes, a pressão de memória fez uma execução incompleta da suíte do Saldo, que foi refeita isoladamente e depois em suíte completa.
- O QA3 preliminar foi executado nessa máquina e teve 34 timeouts de 2 s (0,23%). A causa não foi confirmada. A medição oficial do QA3 é no MVP2, em nuvem.

## Subida das aplicações (ensaio)

- O procedimento de subir as APIs precisa incluir o publicador, com `--spring.profiles.active=publicador` e sem servidor HTTP. Sem ele, os eventos ficam na outbox e o Saldo não é atualizado.
- Verificação do publicador: a consulta `select count(*) filter (where publicado_em is null) from evento_outbox;` deve dar 0 depois de alguns segundos. Uma fila vazia não é prova de que o publicador está rodando.
- Em um ensaio, os logs do publicador devem ser gravados em arquivo novo a cada subida.
