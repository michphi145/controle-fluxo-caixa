# F2 — Queda do consumidor (Saldo)

Status: concluído (ensaio prévio, 13/12/2026)

## Objetivo

Verificar que mensagens publicadas com o consumidor parado ficam aguardando na fila e são aplicadas uma única vez depois da retomada.

## Resultado

- Com o Saldo parado, um crédito de R$ 25,00 foi aceito. A fila `consolidacao.movimentacoes` ficou com 1 mensagem e 0 consumidores (02-fila-com-saldo-parado.txt).
- Depois da retomada, o movimento do dia ficou com líquido de 8500 centavos (créditos 12500, débitos 4000), conforme 03-movimento-apos-retomada.txt.
- Depois da retomada, a fila ficou com 0 mensagens e 1 consumidor (04-fila-apos-retomada.txt).

## Arquivos

- 01-registro-com-saldo-parado.txt
- 02-fila-com-saldo-parado.txt
- 03-movimento-apos-retomada.txt
- 04-fila-apos-retomada.txt

## Limitações

- Nenhuma além da própria rodada. Ensaio local, não é a evidência oficial.
