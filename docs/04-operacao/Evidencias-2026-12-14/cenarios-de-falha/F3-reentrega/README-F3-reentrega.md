# F3 — Reentrega, rodada oficial

Status: concluído com limitação (rodada oficial, 14/12/2026)

## Objetivo

Verificar que o mesmo evento, reenviado, produz um único efeito no saldo.

## Resultado

- Com o Saldo parado (PID registrado como SaldoRetomada), um débito de R$ 20,00 foi aceito (lançamento registrado em 02-registro-com-saldo-parado.txt).
- Com o Saldo parado, a fila `consolidacao.movimentacoes` ficou com 1 mensagem e 0 consumidores (03-fila-com-saldo-parado.txt).
- A mensagem foi lida pela API de gerenciamento com `ack_requeue_true`, sem sair da fila, e salva em 04-mensagem-original.json (routing key `lancamento.registrado`, sem redelivery).
- Depois da subida do Saldo (PID registrado como SaldoF3), o movimento de 14/12/2026 ficou com créditos de 2500, débitos de 6000 e líquido de -3500 centavos (05-movimento-antes-reenvio.txt). Os débitos incluem os R$ 40,00 da F1 e os R$ 20,00 deste cenário.
- Reenvio com o mesmo corpo e as mesmas propriedades, pela API de publicação do exchange `caixa.movimentacoes`: `routed=True` (07-reenvio.txt).
- Logo após o reenvio, a fila ficou com 0 mensagens e 1 consumidor (08-fila-apos-reenvio.txt).
- Quinze segundos depois, o movimento continuou com créditos de 2500, débitos de 6000 e líquido de -3500 (09-movimento-apos-reenvio.txt). A fila seguiu com 0 mensagens e 1 consumidor (10-fila-depois-consumo.txt).

## Arquivos

- 02-registro-com-saldo-parado.txt
- 03-fila-com-saldo-parado.txt
- 04-mensagem-original.json
- 05-movimento-antes-reenvio.txt
- 06-fila-antes-reenvio.txt
- 07-reenvio.txt
- 08-fila-apos-reenvio.txt
- 09-movimento-apos-reenvio.txt
- 10-fila-depois-consumo.txt

## Limitação

- O log do Saldo não registra descarte de duplicata, então não há linha no log que prove a rejeição do reenvio. A prova de efeito único é o movimento permanecer em -3500 depois do reenvio, com a mensagem consumida. A captura da fila foi feita depois do consumo, não durante a entrega; por isso a fila aparece vazia no arquivo 08.
