# QA1 — Serviço de saldo indisponível, rodada oficial

Status: parte pela API concluída (rodada oficial, 14/12/2026). A demonstração em tela é feita na apresentação.

## Objetivo

Com o serviço de Saldo fora do ar, o operador consegue registrar uma movimentação e encontrá-la na listagem de Lançamentos.

## Resultado

- Consulta ao Saldo com o serviço parado: falha de conexão, como esperado (QA1-01-saldo-parado.txt).
- Registro de crédito de R$ 50,00 com dataReferencia 14/12/2026 com o Saldo parado: aceito, com id dc28630d-5606-473d-8505-151d4e7bf8f8 (QA1-02-registro-saldo-parado.txt).
- O lançamento aparece na listagem de Lançamentos do dia (QA1-03-listagem.txt).
- Fila `consolidacao.movimentacoes` com 1 mensagem e 0 consumidores enquanto o Saldo estava parado (QA1-04-fila-saldo-parado.txt).
- Depois da retomada, o movimento de 14/12/2026 ficou com créditos de 7500, débitos de 7000 e líquido de 500 centavos, incluindo o crédito de R$ 50,00 (QA1-05-movimento-apos-retomada.txt).
- Fila principal com 0 mensagens e 1 consumidor depois da retomada (QA1-06-fila-apos-retomada.txt).

## Observação

A fila `consolidacao.movimentacoes.falhas` mostra 1 mensagem. Essa é a mensagem da falha do F4, que ficou na DLQ como registro. Ela não foi gerada por este cenário.

## Demonstração em tela

A lista acessível e a mensagem de indisponibilidade do saldo são mostradas ao vivo na apresentação.

## Arquivos

- QA1-01-saldo-parado.txt
- QA1-02-registro-saldo-parado.txt
- QA1-03-listagem.txt
- QA1-04-fila-saldo-parado.txt
- QA1-05-movimento-apos-retomada.txt
- QA1-06-fila-apos-retomada.txt
