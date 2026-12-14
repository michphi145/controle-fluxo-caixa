# Método de Arquitetura — Controle de Caixa

**Descrição:** Define os princípios verificáveis, o fluxo de trabalho e os limites de atuação da arquitetura no projeto.

Owner: Arquitetura
Status: vigente
Revisado em: 10/12/2026

## 1. Golden Rules e Mandates

O projeto separa as diretrizes de arquitetura em dois níveis de rigor: as Golden Rules (que orientam) e os Mandates (que bloqueiam).

### Golden Rules (Orientam Decisões)
São os valores que guiam a arquitetura. A violação gera discussão em revisão e ajuste de rota, mas não bloqueia automaticamente o trabalho.

- **G1 — Contrato antes de implementação.** A definição da interface (ABB) precede a construção do mecanismo (SBB).
- **G2 — Referenciar, não copiar.** A duplicação de informação é a raiz da desatualização.
- **G3 — Mudança que quebra contrato exige MAJOR.** A estabilidade da interface é o que permite a evolução segura.

### Mandates (Não Negociáveis)
São regras de bloqueio. Se violadas, a transição de status ou a aceitação da entrega é **automaticamente rejeitada**, sem exceções.

- **M1 — Nenhum SBB sem ABB definido.** Um Building Block não pode ir para `vigente` sem ter a camada de contrato (ABB) publicada.
- **M2 — Toda transição de status registra o aprovador no histórico.** O status no cabeçalho é inválido se não houver a linha `Data | O que mudou | Aprovador` no documento.
- **M3 — O índice lista apenas proposto, adiado ou vigente.** Artefatos substituídos ou obsoletos vão obrigatoriamente para a pasta `archive/` e não ocupam linha no `INDICE.md`.
- **M4 — O campo "Em uso" é exclusivo do atributo Aplicação.** Usar "em uso" como status (no lugar de `vigente`/`obsoleto`) bloqueia a validação do artefato.

## 2. Fluxo de Trabalho e Gates

O ciclo de vida da demanda é dividido em etapas com **Gates de decisão**. O fluxo completo está mapeado no diagrama:

`05-diagramas/01-negocio/01-fluxo-de-demandas.mmd`

### O que é um Gate?

Um **Gate** é um ponto de verificação obrigatório onde o artefato só avança se cumprir critérios específicos. Ele não é uma etapa de trabalho (onde se produz algo), mas sim uma **barreira de qualidade** (onde se decide se o que foi produzido está pronto).

Cada Gate tem três elementos:
1. **Critério de entrada:** O que precisa existir para o artefato chegar ao Gate (ex: o checklist preenchido).
2. **Aprovação:** Quem decide se o artefato passa (a Arquitetura, conforme a tabela 8.2 da Governança).
3. **Consequência:** O que acontece se o Gate não for aprovado (ex: o requisito volta para ajuste ou é movido para o `02-solucao/03-requisitos-nao-alocados.md`).

No projeto, os dois principais Gates são:
- **Gate de Entrada (Avaliação de Negócio):** Decide se uma Ideia Bruta vira um Requisito Formal (RF) e entra no fluxo de refinamento.
- **Gate de Saída (Refinamento):** Decide se um Requisito Refinado está pronto para entrar no Refinamento de Tecnologia.

## 3. Entrada e Saída por Artefato

| Artefato | Entra quando | Está pronto quando | Aprova | Se violado |
|---|---|---|---|---|
| **Intake** | Ideia bruta recebida | Avaliada no Gate de Entrada | Arquitetura | Fica fora do fluxo |
| **Requisito (RF)** | Aprovado no Intake | Passou no Checklist 05 | Arquitetura | Volta para ajuste |
| **Building Block** | Requisito demanda contrato | Checklist de Reuse Readiness completo | Arquitetura | Não é consumido |
| **ADR** | Decisão que dói se for refeita | Status `vigente` + critério C# citado | Arquitetura | Decisão é reaberta |
| **Entrega (MVP)** | Requisito passou no Checklist 06 | Critério de aceite cumprido | Arquitetura | Não é declarada concluída |

## 4. Limites (O que NÃO é Decisão Arquitetural)

Os itens abaixo não exigem ADR nem criação de Building Block. A decisão fica com o time de desenvolvimento:

- Escolha de biblioteca interna sem impacto em contrato.
- Formato de log, nomes de campo, estilo de código.
- Otimização de performance que não altera interface pública.

## 5. Como o Método Evolui

Mudança de método é registrada por um novo ADR que substitui a regra anterior. Não há alteração do método sem o devido registro formal.

## 6. Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | criação do documento | Arquitetura |