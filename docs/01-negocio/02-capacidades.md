# Capacidades — Controle de Caixa

**Descrição:** Define as capacidades de negócio (Cn) e de suporte ao negócio (Csn) do sistema, separando o cenário atual (AS-IS) do cenário desejado (TO-BE).

Owner: Arquitetura
Status: vigente
Revisado em: 14/12/2026

## 1. Capacidades de Negócio (Cn)

### 1.1 Cenário Atual (AS-IS)

*O case não detalha a solução atual do comerciante. Portanto, as capacidades abaixo representam os gaps que a nova solução precisa preencher, independentemente da forma como o controle é feito hoje.*

| ID | Capacidade | Lacuna (Gap) no AS-IS |
|---|---|---|
| `Cn-01` | **Controlar Lançamentos** | O controle atual não garante a rastreabilidade e a consulta eficiente dos lançamentos por período. |
| `Cn-02` | **Consolidar Saldo Diário** | O controle atual não oferece uma visão consolidada do saldo diário. |

### 1.2 Cenário Desejado (TO-BE)

| ID | Capacidade | Descrição | Domínio Core / Subdomínio |
|---|---|---|---|
| `Cn-01` | **Controlar Lançamentos** | Registrar créditos e débitos e listar os lançamentos por período. | `Dmc-01` / `Sub-01` |
| `Cn-02` | **Consolidar Saldo Diário** | Calcular e disponibilizar o saldo diário consolidado. | `Dmc-01` / `Sub-02` |

## 2. Capacidades de Suporte ao Negócio (Csn)

Estas capacidades são **transversais** e sustentam as capacidades de negócio (`Cn`). Elas serão detalhadas e implementadas na camada de solução.

| ID | Capacidade | Descrição | Origem no Case |
|---|---|---|---|
| `Csn-01` | **Segurança** | Autenticação, autorização e criptografia dos dados. | Diferencial: "Segurança" |
| `Csn-02` | **Auditoria** | Rastreabilidade dos lançamentos e registro de trilha de auditoria. | Diferencial: "Rastreabilidade" |
| `Csn-03` | **Alta Disponibilidade** | O serviço de lançamentos não pode cair se o consolidado cair. | RNF Obrigatório |
| `Csn-04` | **Resiliência** | Suportar 50 req/s no consolidado com ≤5% de perda. | RNF Obrigatório |
| `Csn-05` | **Recuperação** | Garantir que o sistema e os dados sejam restaurados a um estado íntegro após uma falha. | Diferencial: "Recuperação de falhas" |
| `Csn-06` | **Integração** | Definir o contrato da API HTTP e a comunicação entre os serviços (eventos), para que o núcleo funcione com outros sistemas sem gerar valor direto ao comerciante. | Definição da análise |

## 3. Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | criação do documento | Arquitetura |
| 14/12/2026 | Csn-06 Integração criado. Escopo: contrato da API HTTP e comunicação entre serviços por eventos. A exportação CSV não entra aqui, por ser parte do núcleo. | Arquitetura |
