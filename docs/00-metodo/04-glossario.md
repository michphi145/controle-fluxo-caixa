# Glossário — Controle de Caixa

**Descrição:** Define os termos, siglas e conceitos utilizados nos documentos de método e artefatos do projeto.

Owner: Arquitetura
Status: vigente
Revisado em: 10/12/2026

Termos e siglas de método e artefato. Termos de negócio ficam em 01-negocio/03-dominios.md.

## Building Block (BB)
Artefato que viabiliza reuso. Separa o que o bloco garante (ABB — Architecture Building Block, contrato versionado, tecnologicamente agnóstico) de como está implementado hoje (SBB — Solution Building Block, substituível). Tem dono e status. Um Building Block pode ter mais de um SBB.
- **Onde:** `03-decisoes/building-blocks/`
- **Prefixo:** `BB-XX`

## ABB — Architecture Building Block
A camada do Building Block que define o que é garantido: propósito, garantias verificáveis, interface publicada (contrato), dentro e fora do escopo. Não menciona tecnologia. Muda só quando a garantia muda; mudança que quebra a interface exige MAJOR.

## SBB — Solution Building Block
A camada do Building Block que define como está implementado hoje: produto, stack, versão, consumidores. Substituível; trocar SBB não altera o ABB desde que as garantias e a interface sejam preservadas.

## ADR — Architecture Decision Record
Registro de uma decisão arquitetural pontual: contexto, decisão, alternativas descartadas e consequências. Imutável após aceito; revisão = novo ADR que substitui. Um ADR por arquivo.
- **Onde:** `03-decisoes/adr/`
- **Prefixo:** `ADR-NNN`

## Racional da Solução (meta-ADR)
Critérios transversais (`Ct-01..Ct-n`) e premissas de valor que sustentam vários ADRs. Cada ADR cita o critério que o sustenta. Só existe se houver ≥2 ADRs com critério comum.
- **Onde:** `02-solucao/00-racional-solucao.md`

## Critério Transversal (Ct-01..Ct-n)
Regra de decisão que se aplica a toda a arquitetura. Não é uma capacidade de negócio.
- **Exemplo:** Ct-01 — Contrato antes de implementação.

## Capacidade de Negócio (Cn-01..Cn-n)
Habilidade principal do negócio (o que o sistema faz na ponta para gerar valor direto).
- **Onde:** `01-negocio/02-capacidades.md`
- **Exemplo:** Cn-01 — Controlar Lançamentos.

## Capacidade de Suporte ao Negócio (Csn-01..Csn-n)
Habilidade transversal que sustenta as capacidades de negócio (como segurança, dados ou observabilidade). Ela não gera valor direto, mas sem ela as capacidades de negócio não funcionam de forma segura ou confiável.
- **Onde:** `02-solucao/01-arquitetura-alvo.md` (Temas transversais)
- **Exemplo:** Csn-01 — Segurança.

## Domínio (Dm-01..Dm-n)
Área de conhecimento do negócio onde as regras e a linguagem são consistentes.
- **Onde:** `01-negocio/03-dominios.md`

## Subdomínio (Sub-01..Sub-n)
Subdivisão de um domínio. A hierarquia é representada por `Sub-01.1` (filho de `Sub-01`).
- **Onde:** `01-negocio/03-dominios.md`

## Entrega
Fatia planejada no plano de transição. Tem pré-condições, o que muda e critério de aceite próprio.
- **Onde:** `02-solucao/02-plano-de-transicao.md`

## Critério de aceite
Prova de que a entrega está completa. É a condição objetiva que precisa ser atendida para que a entrega seja declarada concluída.
- **Onde é aplicado:** `02-solucao/02-plano-de-transicao.md` (na tabela de entregas).
- **Exemplo:** contrato api-v1.2 publicado; teste de contrato passando.

## Critério de sucesso
Prova de que a ambição (visão de arquitetura) foi atingida. Mede o efeito no tempo, não apenas a conclusão da tarefa.
- **Onde é aplicado:** `02-solucao/01-arquitetura-alvo.md` (na tabela de rastreabilidade da visão).
- **Exemplo:** disponibilidade ≥99,5% por 3 meses, com medição registrada em `05-operacao/evidencias/`.

## Status
- `vigente`: documento/artefato vale hoje.
- `obsoleto`: substituído ou fora de uso; aponta substituto.
- `proposto`: só Building Block e ADR, antes de aprovação.
- `aceito`: só ADR, após aprovação.
- `rejeitado`: só ADR, alternativa descartada.
- `substituído por ADR-NNN`: só ADR.

## Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | criação do documento | Arquitetura |