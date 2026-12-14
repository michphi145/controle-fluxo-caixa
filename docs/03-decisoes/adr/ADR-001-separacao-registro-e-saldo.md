# ADR-001. Separação entre registro e saldo diário

> **Status:** vigente. Ver [índice de decisões](../INDICE.md).
> **Aplicação:** em uso (MVP1).
> **Critérios:** Ct-02, Ct-05.
> **Relaciona-se com:** Arquitetura alvo, ADR-002 e ADR-005.

## Contexto

O comerciante precisa registrar lançamentos mesmo quando o saldo diário está indisponível. O case exige que o registro não dependa do cálculo do saldo.

## Alternativas

| Alternativa | Trade-off para o Controle de Caixa |
|---|---|
| **Monólito modular** | Um processo simplifica implantação e operação. O registro e a consulta compartilham a mesma unidade de execução. Separar a execução do processamento do saldo seria necessário para demonstrar o isolamento de falhas entre processos. |
| **Microsserviços com dois serviços independentes** | É o desenho adotado. Lançamentos e Saldo diário podem ser interrompidos e atualizados separadamente. Em troca, a atualização assíncrona exige controlar pendências, reentregas e a defasagem do saldo. |
| **SOA com barramento corporativo** | Pode aproveitar uma infraestrutura de integração existente e compartilhar mediação e governança. O cenário descreve apenas dois serviços e um consumidor. Um barramento dedicado acrescentaria configuração e operação para um fluxo único. |

## Decisão

Adotar **microsserviços com dois serviços independentes**: Lançamentos e Saldo diário (Consolidação). A confirmação do registro ocorre após a gravação em Lançamentos, enquanto o Saldo diário incorpora a movimentação em seguida, de forma assíncrona.

## Consequências

- O registro não depende da disponibilidade do saldo.
- A atualização do saldo é assíncrona e pode ficar temporariamente defasada.
- A separação física exige mecanismos de entrega de eventos (ADR-002) e persistência transacional (ADR-005).

## Histórico

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | Criação do documento | Arquitetura |
| 14/12/2026 | Status ajustado para vigente, com aplicação em uso, e critérios Ct citados. | Arquitetura |
| 14/12/2026 | Arquivo renomeado conforme a nomenclatura. Cabeçalho, status e referências atualizados. | Arquitetura |
