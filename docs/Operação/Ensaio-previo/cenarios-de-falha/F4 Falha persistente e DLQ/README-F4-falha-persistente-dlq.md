# F4 — Falha persistente e DLQ

Status: concluído (ensaio prévio, 13/12/2026)

## Objetivo

Verificar que uma falha persistente leva a mensagem para a fila de falhas (DLQ) e que o reenvio, depois da correção, aplica o efeito uma única vez.

## Resultado

- Débito de R$ 10,00 com o id do evento db4dd110-35c1-4ea5-a6dd-49431062de0e e lançamento bdfdd5aa-0e79-47d6-8309-dd46da6922d1 (01-id-evento-falhado.txt). A falha foi injetada com `FALHA_EVENTO_ID`.
- A fila de falhas `consolidacao.movimentacoes.falhas` ficou com 1 mensagem, e a fila principal ficou com 0 mensagens e 1 consumidor (02-dlq-apos-tentativas.txt).
- Durante a falha, o líquido do dia permaneceu em 8500 centavos (03-movimento-durante-falha.txt).
- O log do run que falhou (caixa-saldo-f4.log) registra a falha injetada para o evento db4dd110-35c1-4ea5-a6dd-49431062de0e, com "Retries exhausted" às 20:23:50 e rejeição sem reenfileirar.
- Depois da retirada da falha e do reenvio, o líquido ficou em 7500 centavos (débitos 5000, créditos 12500), conforme 05-movimento-apos-reenvio.txt.
- Depois do reenvio, a fila de falhas continua com 1 mensagem, e a principal com 0 mensagens e 1 consumidor (06-filas-apos-reenvio.txt). A mensagem na DLQ permanece como registro da falha; o reenvio publicou uma cópia na fila principal.

## Observação

O log de correção (caixa-saldo-f4-correcao.log) não contém o id do evento, o que é esperado: ele registra o reenvio, não a falha.

## Arquivos

- 01-id-evento-falhado.txt
- 02-dlq-apos-tentativas.txt
- 03-movimento-durante-falha.txt
- 04-reenvio.txt
- 05-movimento-apos-reenvio.txt
- 06-filas-apos-reenvio.txt
