# QA8 — Exposição das rotas

Status: concluído com critério revisado (ensaio prévio, 13/12/2026).

## Objetivo

A entrada pública atende as rotas de negócio autorizadas e bloqueia `/api/interna` e `/actuator`.

## Critério revisado em 13/12/2026

A versão anterior do critério também exigia que a identidade técnica da Consolidação acessasse o recorte pela integração interna. Esse trecho foi removido, porque o canal escolhido é RabbitMQ e o feed por cursor foi analisado como alternativa, não adotado. A rota de feed não existe no código, e não está prevista para MVP2.

## Resultado

- Listagem de Lançamentos pela borda, com credencial: `200`.
- Saldo do dia pela borda, com credencial: `200`.
- `/api/interna/v1/lancamentos/feed` pela borda, sem credencial: `403`.
- `/api/interna/v1/lancamentos/feed` pela borda, com credencial: `403`.
- `/actuator/health` pela borda: `403`.
- Arquivo: qa8-rotas-na-borda.txt.

## Arquivos

- qa8-rotas-na-borda.txt
