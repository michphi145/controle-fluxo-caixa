# F3 — Reentrega

Status: concluído com limitação (ensaio prévio, 13/12/2026)

## Objetivo

Verificar que o mesmo evento, reenviado, produz um único efeito no saldo.

## Resultado

- Débito de R$ 20,00 com o id do evento a38e1f06-454e-4536-a4d6-781ef393c7a2 (01-id-evento-reenviado.txt).
- O reenvio foi roteado: "Roteado: True" (02-reenvio.txt). A primeira tentativa de reenvio falhou por conexão fechada e foi registrada como 02-reenvio-tentativa-falha.txt. A tentativa falha ocorreu antes de o endpoint de gerenciamento responder, e o reenvio foi refeito com sucesso.
- O líquido do dia permaneceu em 6000 centavos antes e depois do reenvio (03-movimento-apos-reenvio.txt e 03b-movimento-apos-reenvio.txt).
- A captura da fila do momento do reenvio não foi feita: a tentativa de listar as filas com os containers parados falhou (04b-filas-apos-reenvio-tentativa-falha.txt, vazio).
- A captura de fila posterior à rodada (04c-filas-posterior-a-rodada.txt) mostra `consolidacao.movimentacoes` com 0 mensagens e 0 consumidores, com o Saldo parado. Ela não é do momento do reenvio.

## Limitação

A prova de que a segunda entrega foi aplicada uma única vez depende de duas coisas: a fila estar vazia e o saldo permanecer em 6000. Não há log de consumo do momento do reenvio, e isso precisa aparecer no relatório como limitação. Para a rodada oficial, capturar a fila e o log no mesmo instante do reenvio.

## Arquivos

- 01-id-evento-reenviado.txt
- 02-reenvio-tentativa-falha.txt
- 02-reenvio.txt
- 03-movimento-apos-reenvio.txt
- 03b-movimento-apos-reenvio.txt
- 04b-filas-apos-reenvio-tentativa-falha.txt
- 04c-filas-posterior-a-rodada.txt
