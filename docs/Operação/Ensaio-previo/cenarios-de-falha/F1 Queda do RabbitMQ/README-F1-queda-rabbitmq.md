# F1 — Queda do RabbitMQ

Status: concluído (ensaio prévio, 13/12/2026)

## Objetivo

Verificar que um lançamento aceito com o RabbitMQ parado fica pendente na outbox e é publicado depois que o broker volta, sem perda.

## Resultado

- Débito de R$ 40,00 aceito com o RabbitMQ parado (lançamento 02c24ba0-7e3a-4fed-abb4-7f7e1f2eb233).
- Com o broker parado, a outbox ficou pendente (`publicado_em` vazio), com `tentativas` = 3 e erro "Connection refused" (02-outbox-broker-fora.txt).
- Depois do retorno do broker, o evento foi publicado: `tentativas` = 4 e `publicado_em` = 2026-12-13 22:44:30 UTC, que equivale a 19:44:30 no horário de Brasília (05-outbox-publicada-apos-retorno.txt).
- A coluna `ultimo_erro` manteve o último erro mesmo depois da publicação. A leitura de publicação deve usar `publicado_em`, não `ultimo_erro`.
- A fila `consolidacao.movimentacoes` foi conferida depois do retorno (04-filas-apos-retorno.txt). Confirmar o número de mensagens nesse arquivo antes de citá-lo no relatório.

## Arquivos

- 01-registro-broker-fora.txt
- 02-outbox-broker-fora.txt
- 03-outbox-apos-retorno.txt
- 04-filas-apos-retorno.txt
- 05-outbox-publicada-apos-retorno.txt

## Limitações

- Nenhuma além da própria rodada. Ensaio local, não é a evidência oficial.
