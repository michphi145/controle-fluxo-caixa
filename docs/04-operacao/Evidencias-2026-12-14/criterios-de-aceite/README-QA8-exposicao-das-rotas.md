# QA8 — Exposição das rotas, rodada oficial

Status: concluído com critério revisado (rodada oficial, 14/12/2026).

## Objetivo

A entrada pública atende as rotas de negócio autorizadas e bloqueia `/api/interna` e `/actuator`.

## Critério revisado

A versão anterior do critério também exigia que a identidade técnica da Consolidação acessasse o recorte pela integração interna. Esse trecho foi removido, porque o canal escolhido é RabbitMQ e o feed por cursor foi analisado como alternativa, não adotado. A rota de feed não existe no código e não está prevista para o MVP2.

## Resultado

- Listagem de Lançamentos pela borda, com credencial: `HTTP 200`.
- Listagem de Lançamentos pela borda, sem credencial: `HTTP 401`.
- Saldo do dia pela borda, com credencial: `HTTP 200`.
- `/api/interna/v1/lancamentos/feed` pela borda, sem credencial: `HTTP 403`.
- `/api/interna/v1/lancamentos/feed` pela borda, com credencial: `HTTP 403`.
- `/actuator/health` pela borda: `HTTP 403`.

Arquivo: qa8-rotas-na-borda.txt.

## Ponto de atenção

A configuração da borda (`nginx/nginx.conf`) remove o cabeçalho `WWW-Authenticate` do 401, para o navegador não abrir o diálogo de login durante a demonstração. Os códigos de resposta do QA8 não mudam por isso, mas a decisão não segue o RFC 7235 à risca. Está registrada no `HANDOFF.md`.

## Limitações

- O acesso interno da identidade da Consolidação ao feed e ao recorte não foi testado: a rota não existe no código, e o critério foi revisado para refletir isso.
