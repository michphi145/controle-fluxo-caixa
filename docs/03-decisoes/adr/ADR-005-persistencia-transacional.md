# ADR-005. Persistência transacional do registro

> **Status:** vigente. Ver [índice de decisões](../INDICE.md).
> **Aplicação:** em uso (MVP1).
> **Critérios:** Ct-02, Ct-05.
> **Relaciona-se com:** ADR-001, ADR-002 e QA1.

## Contexto

Ao registrar um lançamento, três gravações precisam acontecer juntas: a chave de idempotência da solicitação, o lançamento e o evento da outbox. Se uma delas ficar de fora, o sistema pode confirmar um lançamento sem evento (a consolidação nunca o recebe) ou publicar um evento sem lançamento.

## Alternativas

| Alternativa | Trade-off para o Controle de Caixa |
|---|---|
| **Transação única no PostgreSQL com JdbcTemplate** | Controle explícito do SQL e das gravações na mesma transação. Exige escrever o SQL da outbox e das chaves. É a opção adotada. |
| **JPA com entidades** | Menos código de persistência, mas esconde o momento exato da gravação e facilita gravações fora da transação. |
| **Publicar direto no canal, sem outbox** | Evita a tabela de eventos, mas perde o evento se a publicação falhar depois do commit. Não atende à continuidade do registro (ADR-002). |

## Decisão

- A chave de idempotência, o lançamento e o evento da outbox são gravados na mesma transação.
- A chave tem unicidade por estabelecimento.
- Uma solicitação sem chave recebe `400`. Uma chave reutilizada com conteúdo diferente recebe `422`. Uma repetição com o mesmo conteúdo devolve o resultado original, sem novo efeito.
- O estado de publicação da outbox (`publicado_em`, número de tentativas e último erro) entra na primeira fatia ponta a ponta, junto com o publicador ativo.

## Consequências

A conta que registrou o lançamento fica gravada na chave de idempotência, na mesma transação. Por isso a API expõe quem registrou cada lançamento sem uma tabela de auditoria separada (Csn-02).

O registro depende da disponibilidade do PostgreSQL de Lançamentos, e não do canal. Se o canal cair, o evento fica pendente na outbox e segue na próxima tentativa.

## Abrangência dos bancos

A transação única com PostgreSQL vale para os dois serviços. No Lançamentos, grava a chave de idempotência, o lançamento e o evento da outbox. Na Consolidação, grava o ID do evento processado e atualiza a projeção do movimento líquido diário na mesma transação. Os dois bancos são PostgreSQL: o do Lançamentos e o do Saldo, este na porta 5433.

## Histórico

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | Criação do documento | Arquitetura |
| 12/12/2026 | Status alterado para Definida (implementada no MVP1). | Arquitetura |
| 14/12/2026 | Status ajustado para vigente, com aplicação em uso, e critérios Ct citados. Consequência sobre a conta registrada na idempotência (Csn-02) incluída. | Arquitetura |
| 14/12/2026 | Arquivo renomeado conforme a nomenclatura. Cabeçalho, status e referências atualizados. | Arquitetura |
