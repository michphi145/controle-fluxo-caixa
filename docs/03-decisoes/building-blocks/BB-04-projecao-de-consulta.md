# BB-04 — Projeção de consulta e saldo diário

> **Tipo:** ABB (garantias) com SBB (implementação)
> **Domínio:** Dados
> **Owner:** Michele Philemon da Paixão
> **Status:** vigente
> **Aplicação:** em uso
> **Versão do BB:** 0.2.0
> **Contrato:** `specs/03-saldo-diario/openapi.yaml`
> **Revisado em:** 12/12/2026
> **Capacidade:** CAP-02 Consultar o saldo diário (domínio, não transversal, `docs/01-negocio/01-capacidades.md`)
> **Requisitos (drivers):** RF6 a RF9, RF12, RNF2, RNF3, DC2, DC3
> **Decisão:** ADR-003 — projeção e reconstrução, em `docs/03-decisoes/adr/ADR-003-projecao-e-reconstrucao.md`

---

## 1. ABB — O que o building block garante (contrato)

### Propósito
Responder, para qualquer data ou intervalo, o movimento líquido diário a partir das movimentações registradas.

### Garantias verificáveis
- Para cada dia, o movimento líquido é a soma dos créditos menos os débitos da data de referência.
- Um lançamento retroativo altera apenas o movimento da data afetada.
- O intervalo de consulta é limitado a 366 dias. Intervalo inválido recebe `400` com o tipo de problema `periodo-invalido`.
- Todos os valores são inteiros em centavos.
- Uma data sem movimentação retorna zero nos três campos.

### Interface publicada
- Contrato: `specs/03-saldo-diario/openapi.yaml`, rotas `GET /api/v1/movimentos-diarios/{data}` e `GET /api/v1/movimentos-diarios?inicio&fim`.
- Protocolo: HTTP com JSON, com credencial de consulta ou operação.
- Versionamento: semver. MAJOR muda o formato da resposta ou o significado do movimento líquido. MINOR adiciona campo. PATCH corrige comportamento interno.

### Dentro do escopo
- Consulta de movimento líquido por data e por intervalo.

### Fora do escopo
- Reconstrução da projeção a partir do histórico, prevista na ADR-003 e não implementada.
- Cache de intervalos longos, a ser avaliado com o QA3.

---

## 2. SBB — Como está implementado hoje

> Implementações são substituíveis. Trocar SBB não altera o ABB acima, desde que as garantias e a interface sejam preservadas.

| SBB | Status | Consumidor(es) | Notas |
|---|---|---|---|
| Projeção derivada em PostgreSQL (`projecao_diaria`), com o cálculo do movimento líquido na leitura | em uso | painel, consultas | Guarda créditos e débitos. O movimento líquido é calculado na leitura |
| Projeção com movimento líquido armazenado | alternativa | — | Não adotada. Exigiria recálculo a cada retroativo |

### Dependências entre building blocks
- RabbitMQ (ADR-002), de onde vêm os eventos que alimentam a projeção.
- BB-01, para a credencial de consulta.

---

## 3. Requisitos atendidos (referência, não cópia)

> Fonte única: `docs/01-negocio/04-requisitos.md`. Este building block apenas rastreia.

| ID (04-requisitos.md) | Como o building block atende | Lacuna? |
|---|---|---|
| RF-09 — lançamento retroativo recalcula saldos | Retroativo altera só a data afetada | Não |
| RNF-08 — ampliar capacidade de consulta | Consulta por intervalo, com limite de 366 dias | Sim: o desempenho do intervalo longo depende do QA3 |

---

## 4. Reuse Readiness

- [x] Interface publicada e versionada: `openapi.yaml` da spec 03
- [x] Teste de contrato existe e passa: `MovimentoDiarioTest`, com 12 testes do Saldo
- [x] Consumidor de referência documentado: o painel, no cenário 8
- [x] Dependências externas isoladas: a leitura não depende do formato do evento
- [x] Owner nomeado e ciente do papel de aprovação de bump MAJOR
- [x] Status do ciclo de vida atualizado

---

## 5. Consumidores conhecidos

| Projeto / Módulo | Versão do BB | Status | Notas |
|---|---|---|---|
| Controle de Caixa, painel de demonstração | 0.2.0 | em uso | Cenário 8 |
| Controle de Caixa, Saldo diário | Não se aplica | Não se aplica | Produtor da projeção, não consumidor da interface |

---

## 6. Histórico de mudanças de contrato

| Versão | Data | Tipo | Descrição | Aprovado por |
|---|---|---|---|---|
| 0.1.0 | 09/12/2026 | inicial | Projeção derivada, consulta por data e intervalo | Michele Philemon da Paixão |
| 0.2.0 | 12/12/2026 | PATCH | Contagem de testes corrigida (11). Dependência de eventos apontada para o RabbitMQ. Nome da classe removido (não confirmado). | Michele Philemon da Paixão |
| 14/12/2026 | Revisão de rigor: contagem de testes corrigida de 11 para 12 (MovimentoDiarioTest, 12 métodos @Test); status ajustado para vigente com aplicação em uso | Arquitetura |
| 14/12/2026 | Arquivo renomeado conforme a nomenclatura. Cabeçalho, status e referências atualizados. | Arquitetura |
