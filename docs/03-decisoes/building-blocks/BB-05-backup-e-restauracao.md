# BB-05 — Cópias de segurança e restauração

> **Tipo:** ABB (garantias) com SBB (implementação)
> **Domínio:** Dados
> **Owner:** Michele Philemon da Paixão
> **Status:** proposto
> **Aplicação:** não iniciada
> **Versão do BB:** 0.1.0
> **Contrato:** Não se aplica como interface. A garantia é o procedimento de restauração e a conferência por valores conhecidos
> **Revisado em:** 12/12/2026
> **Capacidade:** CT-04 Persistência e recuperação (transversal, `docs/01-negocio/01-capacidades.md`)
> **Requisitos (drivers):** RF-10, RNF-10, RNF-11, DC-04, QA2
> **Decisão:** sem ADR própria. O procedimento está previsto na seção de dados de `docs/02-solucao/01-arquitetura-alvo.md`

---

## 1. ABB — O que o building block garante (contrato)

### Propósito
Garantir que o histórico oficial de movimentações e a projeção do saldo possam ser recuperados, com valores conferidos.

### Garantias verificáveis
- Toda cópia do histórico oficial e da projeção é criptografada.
- Existe um procedimento de restauração em instância separada.
- Uma restauração é aceita quando o movimento líquido de um dia já registrado é igual ao anterior à cópia.
- Cada serviço tem a sua base e as suas credenciais de cópia, sem compartilhar o banco.

### Interface publicada
- Contrato: Não se aplica como interface HTTP. O procedimento de restauração e a conferência ficam em `docs/`.
- Protocolo: Não se aplica.
- Versionamento: semver sobre o procedimento. MAJOR muda o critério de aceite da restauração. MINOR adiciona conferência. PATCH corrige o passo a passo.

### Dentro do escopo
- Cópias, retenção mínima exigida pelo procedimento e teste de restauração.

### Fora do escopo
- Política final de retenção, frequência e pontos de recuperação, que dependem da arquitetura de referência.
- Gestão das chaves de criptografia, que pertence à operação.

---

## 2. SBB — Como está implementado hoje

> Implementações são substituíveis. Trocar SBB não altera o ABB acima, desde que as garantias e a interface sejam preservadas.

| SBB | Status | Consumidor(es) | Notas |
|---|---|---|---|
| Sem cópias automáticas, volume do contêiner local | estado atual (sem cópia) | desenvolvimento | MVP 1. Recriar o volume apaga o histórico |
| Cópia gerenciada do banco, criptografada | candidato | — | MVP 2 (delta D4 — banco gerenciado com backup), com teste de restauração como evidência |
| Exportação com `pg_dump` | alternativa | — | Independente do provedor, com agendamento próprio |
| Réplica de leitura | alternativa | — | Não substitui a cópia, porque uma alteração errada se propaga |

### Dependências entre building blocks
- BB-04 e o RabbitMQ, cujos dados precisam ser protegidos.

---

## 3. Requisitos atendidos (referência, não cópia)

> Fonte única: `docs/01-negocio/04-requisitos.md`. Este building block apenas rastreia.

| ID (03-requisitos.md) | Como o building block atende | Lacuna? |
|---|---|---|
| RNF10 | Preservação dos valores por cópia criptografada e restauração conferida | Sim: no MVP 1, não há cópia. O teste de restauração está previsto para o MVP 2 |

---

## 4. Reuse Readiness

- [ ] Interface publicada e versionada: Não se aplica como interface, o procedimento ainda precisa de versão
- [ ] Teste de contrato existe e passa: pendente, o script de restauração ainda não existe
- [ ] Consumidor de referência documentado: pendente
- [x] Dependências externas isoladas: cada serviço tem a sua base
- [x] Owner nomeado e ciente do papel de aprovação de bump MAJOR
- [x] Status do ciclo de vida atualizado
- [ ] Separar a restauração verificada em building block próprio (número a definir) quando o script de restauração existir, com versão e teste próprios

---

## 5. Consumidores conhecidos

| Projeto / Módulo | Versão do BB | Status | Notas |
|---|---|---|---|
| Controle de Caixa | Não se aplica | Não se aplica | Ainda sem cópias no MVP 1 |

---

## 6. Histórico de mudanças de contrato

| Versão | Data | Tipo | Descrição | Aprovado por |
|---|---|---|---|---|
| 0.1.0 | 09/12/2026 | inicial | Garantias e procedimento previstos, sem implementação | Michele Philemon da Paixão |
| 14/12/2026 | Revisão de rigor: status com aplicação não iniciada; estado atual descrito como ausência de cópia, não como solução em uso | Arquitetura |
| 14/12/2026 | Arquivo renomeado conforme a nomenclatura. Cabeçalho, status e referências atualizados. | Arquitetura |
