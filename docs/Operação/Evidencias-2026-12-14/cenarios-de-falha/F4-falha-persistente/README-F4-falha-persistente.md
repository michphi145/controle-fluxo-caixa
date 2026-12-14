# F4 — Falha persistente e DLQ, rodada oficial

Status: concluído (rodada oficial, 14/12/2026), com ajuste de roteiro registrado.

## Objetivo

Verificar que uma falha persistente leva a mensagem para a DLQ e que o reenvio, depois da correção, aplica o efeito uma única vez.

## Resultado

- Débito de R$ 10,00 registrado com o Saldo parado (lançamento 35b16562-bd37-4245-b5d6-53e361483e95, 01-registro.txt). Id do evento na outbox: aeb4f1e9-0bdc-43eb-9569-f50e9dcdd4a7 (02-id-evento-falhado.txt).
- O Saldo foi subido com `FALHA_EVENTO_ID` apontando para esse evento. A falha foi injetada e a mensagem foi para a DLQ: `consolidacao.movimentacoes.falhas` com 1 mensagem; a fila principal com 0 mensagens e 1 consumidor (04-dlq-apos-tentativas.txt).
- Durante a falha, o movimento de 14/12/2026 permaneceu em -3500 centavos (05-movimento-durante-falha.txt). O log registra "Retries exhausted" e a falha injetada para o evento (06-log-falha.txt).
- Depois da retirada da falha, a mensagem da DLQ foi copiada sem remoção e reenviada pelo exchange `caixa.movimentacoes` com a routing key `lancamento.registrado` (10-reenvio-routing-key-corrigida.txt).
- O movimento passou para -4500 centavos (débitos 7000), com o débito de R$ 10,00 aplicado uma vez (11-movimento-apos-reenvio-corrigido.txt). A fila principal ficou com 0 mensagens e 1 consumidor; a DLQ continua com 1 mensagem, como registro da falha (12-filas-apos-reenvio-corrigido.txt).
- O id do evento consta em `eventos_processados` (13-evento-processado.txt).

## Ajuste de roteiro

- O primeiro reenvio (06-reenvio.txt) retornou `routed=False`. A mensagem da DLQ traz a routing key `consolidacao.movimentacoes.falhas`, que é a chave da DLQ, e não a chave original do evento. A binding do exchange `caixa.movimentacoes` só casa com `lancamento.registrado`. O roteiro passa a usar a chave original, registrada no log da falha. O arquivo 06 fica como evidência do erro.

## Arquivos

- 01-registro.txt
- 02-id-evento-falhado.txt
- 03-fila-com-saldo-parado.txt
- 04-dlq-apos-tentativas.txt
- 05-movimento-durante-falha.txt
- 05-mensagem-dlq.json
- 06-log-falha.txt
- 06-reenvio.txt
- 07-movimento-apos-correcao.txt
- 08-filas-apos-reenvio.txt
- 10-reenvio-routing-key-corrigida.txt
- 11-movimento-apos-reenvio-corrigido.txt
- 12-filas-apos-reenvio-corrigido.txt
- 13-evento-processado.txt

## Limitações

- Nenhuma para este cenário. Os arquivos 07 e 08 são do primeiro reenvio, com routed=False, e ficam para registro do erro.
