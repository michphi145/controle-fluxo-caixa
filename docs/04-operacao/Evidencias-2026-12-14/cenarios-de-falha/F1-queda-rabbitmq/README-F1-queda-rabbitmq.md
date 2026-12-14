# F1 — Queda do RabbitMQ (rodada oficial)

Status: concluído (rodada oficial, 14/12/2026)

## Objetivo

Verificar que um lançamento aceito com o RabbitMQ parado fica pendente na outbox e é publicado depois que o broker volta, sem perda.

## Resultado

- Débito de R$ 40,00 aceito com o RabbitMQ parado (lançamento 85eba593-8be7-47d3-8dc3-7cc1ff674e61, 02-registro-broker-fora.txt).
- Com o broker parado, a outbox ficou pendente (`publicado_em` vazio), com `tentativas` = 1 e erro "Connection refused" (03-outbox-broker-fora.txt).
- Depois do retorno do broker, o evento foi publicado: `publicado_em` = 2026-12-14 04:18:59 UTC (01:18:59 em Brasília), com `tentativas` = 3 (05-outbox-apos-retorno.txt).
- A coluna `ultimo_erro` manteve a última falha. A leitura de publicação usa `publicado_em`.
- Filas após o retorno: `consolidacao.movimentacoes` com 0 mensagens e 1 consumidor; `consolidacao.movimentacoes.falhas` com 0 (06-filas-apos-retorno.txt).

## Arquivos

- 01-broker-parado.txt
- 02-registro-broker-fora.txt
- 03-outbox-broker-fora.txt
- 04-broker-de-volta.txt
- 05-outbox-apos-retorno.txt
- 06-filas-apos-retorno.txt

## Limitações

- Nenhuma para este cenário.
