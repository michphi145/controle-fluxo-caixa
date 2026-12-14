# Checklist — Refinamento de Tecnologia

Owner: Arquitetura
Status: vigente
Revisado em: 10/12/2026

Use após o requisito estar aprovado no Refinamento de Negócio (05). O foco é avaliar o impacto técnico e arquitetural, e decidir sobre a solução.

## 1. Impacto no Building Block (ABB/SBB)

- [ ] O requisito altera o contrato de algum Building Block (ABB)?
      - Se sim: qual Building Block?
      - O contrato (openapi.yaml) e o histórico de mudanças do BB foram atualizados com a nova versão (MAJOR/MINOR)?
- [ ] O requisito altera apenas a implementação (SBB)?
      - Se sim: qual SBB? A tabela de SBB do Building Block foi atualizada?

## 2. Decisão Arquitetural (ADR)

- [ ] A alteração no Building Block (ou a escolha de um novo SBB) exige uma decisão registrada em ADR?
      - Se sim: o ADR existe em 03-decisoes/adr/?
      - O ADR cita o critério do racional (C#), se aplicável?
- [ ] Se não houver ADR, a justificativa está registrada no próprio Building Block?

## 3. Alocação em Entrega (Destino)

- [ ] O requisito já está alocado em uma entrega do 02-solucao/02-plano-de-transicao.md?
      - Se sim: o critério de aceite da entrega já contempla este requisito?
      - Se não: o requisito foi movido para 02-solucao/03-requisitos-nao-alocados.md (Backlog) ou para a seção "Descartados" (com justificativa)?

## 4. Verificação Final de Rastreabilidade

- [ ] É possível sair do ID do requisito (RF-XX) e chegar até a entrega (ou backlog), passando pela capacidade e pelo Building Block?
      - Exemplo: RF-01 → Cs-01 → BB-01 → Entrega MVP1.
- [ ] Os documentos (04-requisitos, 02-capacidades, building-blocks, 02-plano-de-transicao) apontam uns para os outros por ID?

## Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | criação do documento | Arquitetura |