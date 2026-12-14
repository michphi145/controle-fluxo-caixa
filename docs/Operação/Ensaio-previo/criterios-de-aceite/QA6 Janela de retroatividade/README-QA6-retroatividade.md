# QA6 — Janela de retroatividade

Status: concluído com limitação (ensaio prévio, 13/12/2026)

## Objetivo

Verificar que um lançamento com data de ontem altera o líquido de ontem e preserva o de hoje, e que datas anteriores a ontem ou futuras são recusadas.

## Resultado

- Registro de crédito de R$ 100,00 com `dataReferencia` 12/12/2026: `201`, com a data de referência confirmada na resposta (qa6-retroatividade.txt).
- Líquido de 12/12 foi de 0 para 10000 centavos.
- Líquido de 13/12 permaneceu em 13500 centavos.
- Registros com anteontem (11/12) e amanhã (14/12): `422`.

## Limitação

O critério fala em "fechamento de ontem e abertura de hoje". A API do Saldo não expõe a abertura, então não é possível comprovar diretamente que a abertura de hoje acompanhou o fechamento de ontem. A comprovação feita é do líquido de ontem e da preservação do líquido de hoje.

## Observação

O corpo das respostas `422` não foi capturado nesta rodada. Se a banca pedir, capturar com `curl.exe`.

## Arquivos

- qa6-retroatividade.txt
