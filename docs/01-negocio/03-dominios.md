# Domínios e Subdomínios — Controle de Caixa

**Descrição:** Define o domínio Core, os domínios de suporte (transversais) e a relação de negócio entre eles.

Responsável: Arquitetura
Status: vigente
Revisado em: 12/12/2026

## 1. Domínio Core (Dmc-01)

O **Domínio Core** é a área central do negócio, onde reside a complexidade principal e a razão de existir do sistema. No contexto deste projeto, o Domínio Core é o **Controle de Caixa**, pois resolve o problema central do comerciante (gerenciar o fluxo de caixa e consolidar o saldo diário).

| ID | Domínio | Descrição |
|---|---|---|
| `Dmc-01` | **Controle de Caixa** | Responsável por registrar os lançamentos e calcular o movimento líquido diário. |

### 1.1 Subdomínios

| ID | Subdomínio | Responsabilidade |
|---|---|---|
| `Sub-01` | **Lançamentos** | Registrar créditos e débitos e permitir a consulta dos lançamentos por período. |
| `Sub-02` | **Consolidação** | Calcular e disponibilizar o movimento líquido diário. |

### 1.2 Relação entre os Subdomínios

Para que o movimento líquido diário seja calculado, a Consolidação precisa dos dados registrados nos Lançamentos. No entanto, o registro de lançamentos não pode parar caso a consolidação falhe (Requisito de Alta Disponibilidade).

| O que cruza | Quem depende de quem | O que não pode acontecer |
|---|---|---|
| Dados dos lançamentos (crédito/débito) | A Consolidação depende dos Lançamentos. | Os Lançamentos não podem depender da Consolidação para funcionar. |

## 2. Domínios de Suporte (Transversais)

Os Domínios de Suporte são áreas de responsabilidade que atravessam o Domínio Core. Eles não geram valor direto para o comerciante, mas garantem que o Core funcione de forma segura e confiável.

| ID | Domínio de Suporte | Responsabilidade |
|---|---|---|
| `Dms-01` | **Segurança** | Garantir autenticação, autorização e criptografia no acesso ao sistema. |
| `Dms-02` | **Auditoria** | Garantir a rastreabilidade dos lançamentos e a trilha de auditoria. |
| `Dms-03` | **Confiabilidade** | Garantir a disponibilidade, a resiliência e a recuperação do sistema após falhas. |

*(Nota: As capacidades `Csn-01` a `Csn-06` pertencem a esses domínios de suporte e serão implementadas na camada de solução).*

## 3. Glossário de Negócio

| Termo | Definição |
|---|---|
| Lançamento | Registro único de uma movimentação financeira (crédito ou débito) no caixa, contendo data, valor, descrição e tipo. |
| Crédito | Entrada de valor no caixa. |
| Débito | Saída de valor no caixa. |
| Consolidação | Processo de calcular o saldo diário a partir dos lançamentos registrados. |
| Saldo Diário | Movimento líquido do dia: créditos menos débitos da data de referência. Não inclui abertura. |

## 4. Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | Criação do documento | Arquitetura |
| 12/12/2026 | Glossário atualizado com a definição de lançamento único. | Arquitetura |
| 14/12/2026 | Saldo Diário corrigido: definição sem abertura, conforme a regra P5 e a spec 03. | Arquitetura |

---
