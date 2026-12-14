# F2 — Queda do consumidor (Saldo), rodada oficial

Status: concluído (rodada oficial, 14/12/2026)

## Objetivo

Verificar que mensagens publicadas com o consumidor parado ficam aguardando na fila e são aplicadas uma única vez depois da retomada.

## Resultado

- Com o Saldo parado (PID 16616 encerrado), um crédito de R$ 25,00 foi aceito (lançamento 2c9f1466-00bc-455d-b06c-f5ca7ce15836, 02-registro-com-saldo-parado.txt).
- Com o Saldo parado, a fila `consolidacao.movimentacoes` ficou com 1 mensagem e 0 consumidores (03-fila-com-saldo-parado.txt).
- Depois da retomada (novo PID registrado em pids.txt), o movimento de 14/12/2026 ficou com créditos de 2500, débitos de 4000 e líquido de -1500 centavos (04-movimento-apos-retomada.txt). Os débitos incluem o débito de R$ 40,00 da F1.
- Depois da retomada, a fila ficou com 0 mensagens e 1 consumidor (05-fila-apos-retomada.txt).

## Arquivos

- 02-registro-com-saldo-parado.txt
- 03-fila-com-saldo-parado.txt
- 04-movimento-apos-retomada.txt
- 05-fila-apos-retomada.txt

## Limitações

- Nenhuma para este cenário.

