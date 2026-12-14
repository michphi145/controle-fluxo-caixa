# Requisitos Refinados (Não Alocados)

**Descrição:** Backlog de requisitos que já passaram pelo Refinamento de Negócio (Checklist 05), mas ainda não foram alocados em uma entrega (MVP).

Owner: Arquitetura
Status: vigente
Revisado em: 14/12/2026

## Requisitos na Fila

| ID | Requisito | Capacidade (Csn) | Motivo de não estar em MVP | Data de entrada |
|---|---|---|---|---|
| RF-10, DC1, DC4 | Reconstrução da projeção de saldo a partir dos registros de lançamentos | Csn-05 | Fora do MVP1. Depende da decisão de projeção do ADR-003, que está proposto. | 14/12/2026 |
| QA7 | Alerta de atualização atrasada (verificação de consistência do movimento líquido) | a confirmar | Não executado no MVP1. Previsto no MVP2 como alerta de atraso, conforme o plano de transição. | 14/12/2026 |

## Regra de transição

- **Priorizado:** mover o ID para a tabela de `02-plano-de-transicao.md` (Entrega X) e atualizar o status do requisito em `01-negocio/04-requisitos.md` para `planejado`.
- **Descartado:** mover o ID para `03-decisoes/archive/descartados.md` com justificativa e atualizar o status do requisito para `descontinuado`.

## Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | criação do documento | Arquitetura |
| 14/12/2026 | inclusão de RF-10, DC1 e DC4 (ADR-003) e de QA7, todos fora do MVP1 | Arquitetura |
| 14/12/2026 | IDs no formato da nomenclatura (RF-10). QA7 sem webhook, previsto no MVP2. ADR3 renomeado para ADR-003 e status `proposto`. | Arquitetura |
