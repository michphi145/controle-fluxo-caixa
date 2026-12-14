# QA6 — Janela de retroatividade, rodada oficial

Status: concluído (rodada oficial, 14/12/2026).

## Objetivo

Verificar que um lançamento com data de ontem altera o líquido de ontem e preserva o de hoje, e que datas fora da janela de ontem a hoje são recusadas.

## Resultado

- Crédito de R$ 100,00 com dataReferencia 13/12/2026 aceito com `HTTP 201` (QA6-02-registro-ontem.txt).
- Líquido de 13/12/2026 foi de 0 para 10000 centavos (QA6-01 e QA6-03).
- Líquido de 14/12/2026 permaneceu em -4500 centavos (QA6-04-liquido-hoje.txt).
- Data de 11/12/2026 (anteontem): `HTTP 422`, `urn:caixa:problema:data-fora-da-janela`, com o corpo capturado (QA6-05-422-anteontem.txt).
- Data de 15/12/2026 (amanhã): `HTTP 422`, mesmo problema, com o corpo capturado (QA6-06-422-amanha.txt).

## Arquivos

- QA6-01-liquido-ontem-antes.txt
- QA6-02-registro-ontem.txt
- QA6-03-liquido-ontem-depois.txt
- QA6-04-liquido-hoje.txt
- QA6-05-422-anteontem.txt
- QA6-06-422-amanha.txt

## Limitações

- Nenhuma para este cenário.
