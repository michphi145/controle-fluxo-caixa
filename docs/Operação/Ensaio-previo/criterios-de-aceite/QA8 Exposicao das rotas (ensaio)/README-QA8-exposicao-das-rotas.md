# QA8 — Exposição das rotas

Status: parcial (ensaio prévio, 13/12/2026)

## Objetivo

A entrada pública atende as rotas de negócio autorizadas e bloqueia `/api/interna` e `/actuator`. A identidade técnica da Consolidação acessa o recorte pela integração interna, quando ele estiver disponível.

## Resultado

- Listagem de Lançamentos pela borda, com credencial: `200`.
- Saldo do dia pela borda, com credencial: `200`.
- `/api/interna/v1/lancamentos/feed` pela borda, sem credencial: `403`.
- `/api/interna/v1/lancamentos/feed` pela borda, com credencial: `403`.
- `/actuator/health` pela borda: `403`.
- Arquivo: qa8-rotas-na-borda.txt.

## Limitação

O acesso interno da identidade da Consolidação ao feed e ao recorte não foi testado. As rotas `/api/interna` ainda não existem no código; a borda apenas as recusa. Essa parte do QA8 fica para quando o feed e o recorte forem implementados.

## Arquivos

- qa8-rotas-na-borda.txt

## Decisão de canal (13/12/2026)

A escolha do canal é RabbitMQ (decisão de 13/12/2026). O feed por cursor foi analisado como alternativa e não foi adotado. Por isso, a parte interna do QA8 (acesso da identidade da Consolidação ao feed e ao recorte) não se aplica à solução escolhida.
