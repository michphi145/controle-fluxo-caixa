# QA1 — Serviço de saldo indisponível

Status: parcial (ensaio prévio, 13/12/2026). A parte pela API foi comprovada. Falta a demonstração em tela (lista acessível e indisponibilidade informada ao operador).

## Objetivo

Com o serviço de Saldo fora do ar, o operador consegue registrar uma movimentação e encontrá-la na listagem de Lançamentos.

## Resultado

- Consulta ao Saldo com o serviço parado: falha de conexão, como esperado (qa1-parte-1-saldo-parado.txt).
- Registro de crédito de R$ 50,00 com o Saldo parado: `201`, com a data de referência e o id confirmados na resposta.
- Listagem de Lançamentos do dia: o lançamento aparece.
- Fila `consolidacao.movimentacoes` com 1 mensagem e 0 consumidores, enquanto o Saldo estava parado.
- Depois da retomada do Saldo, o líquido de 13/12 foi de 13500 para 18500 centavos, o que inclui os 5000 centavos do lançamento pendente. A fila voltou a 0 mensagens com 1 consumidor (qa1-parte-2-retomada.txt).

## Pendências

- Demonstração em tela: a lista acessível e a mensagem de indisponibilidade do saldo ainda não foram registradas. Isso fica para a rodada oficial.

## Nomenclatura

O nome oficial do critério é "Serviço de saldo indisponível", conforme decidido em 13/12/2026. O registro anterior dizia "Consolidação indisponível" e foi corrigido.

## Arquivos

- qa1-parte-1-saldo-parado.txt
- qa1-parte-2-retomada.txt
- caixa-saldo-qa1-retomada.log
- caixa-saldo-qa1-retomada.log.err
