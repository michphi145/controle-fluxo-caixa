# Arquitetura Alvo — Controle de Caixa

**Descrição:** Descreve a estrutura da solução, os componentes e como eles se comunicam para atender aos requisitos, mantendo a simplicidade e a resiliência.

Responsável: Arquitetura
Status: vigente
Revisado em: 14/12/2026

## 1. Visão geral da solução

A solução adota uma arquitetura de **serviços separados** para permitir que o registro de lançamentos seja concluído sem esperar pelo cálculo do consolidado.

- **Serviço de Lançamentos:** Gerencia seu próprio banco de dados. Responsável por registrar créditos/débitos, permitir a consulta por período e gerar a exportação CSV do período.
- **Serviço de Consolidação:** Gerencia seu próprio banco de dados. Responsável por calcular o movimento líquido diário e disponibilizar a consulta desse movimento.
- **Comunicação:** A atualização é assíncrona, e o registro é confirmado sem esperar pela fila ou pela Consolidação.

**Princípio de CQRS (no fluxo do consolidado):** No fluxo do consolidado, o registro das movimentações e a consulta ao movimento líquido usam modelos distintos. Lançamentos mantém o histórico oficial e oferece a listagem e a exportação. Consolidação mantém uma projeção de leitura atualizada por eventos.

### 1.1 Componentes

| Componente | Responsabilidade | Subdomínio |
|---|---|---|
| **Serviço de Lançamentos** | Receber, validar e persistir créditos e débitos. Expor a consulta de lançamentos por período e a exportação CSV. | `Sub-01` |
| **Serviço de Consolidação** | Consumir os eventos de lançamentos, calcular e persistir o movimento líquido diário. Expor a consulta do movimento líquido diário. | `Sub-02` |
| **Banco de Dados de Lançamentos** | Armazenar o histórico oficial de lançamentos e a tabela de outbox. | `Sub-01` |
| **Banco de Dados de Consolidação** | Armazenar o movimento líquido apurado por data de referência e os IDs de eventos processados. | `Sub-02` |
| **Fila de Mensagens** | Receber e entregar os eventos de lançamento para o serviço de Consolidação. | Infraestrutura |

## 2. Decisões de Arquitetura

### 2.1 Continuidade do Registro (RNF-01)
- **O que é:** O serviço de Lançamentos grava a movimentação e o evento `LancamentoCriado` na mesma transação do banco e confirma o registro após o commit. Um publicador separado envia o evento à fila. A Consolidação processa o evento quando estiver disponível.
- **Benefício:** Se a fila estiver indisponível, o evento permanece na outbox para nova tentativa. Se a Consolidação estiver indisponível, os eventos aguardam na fila. Em ambos os casos, o comerciante continua registrando lançamentos enquanto o serviço de Lançamentos e seu banco estiverem disponíveis.

### 2.2 Padrão Outbox (Garantia de Entrega)
- **O que é:** O evento é gravado na mesma transação do banco, em uma tabela auxiliar chamada *outbox* (caixa de saída). Um publicador lê essa tabela e envia o evento à fila. O evento só é marcado como "publicado" após a confirmação da fila. Se precisar reenviar, conserva o mesmo ID de evento.
- **Benefício:** A outbox preserva os eventos pendentes. Após a recuperação da fila, o publicador retoma o envio. O movimento líquido consultado pode ficar temporariamente defasado até que a Consolidação aplique esses eventos.

### 2.3 Retry na Publicação
- **O que é:** Quando o publicador não consegue enviar um evento à fila, o evento permanece pendente na outbox (`publicado_em` vazio, `ultimo_erro` e `tentativas` registrados). O publicador tenta novamente no ciclo seguinte, de forma periódica, até a fila confirmar o recebimento.
- **Benefício:** Nenhum evento se perde durante uma falha da fila. A reentrega ocorre no próximo ciclo, sem depender de quem fez o lançamento.
- **Escopo:** A política de retentativa com espera progressiva está registrada para o consumidor da Consolidação (ADR2: três tentativas, com 5 s e 15 s entre elas). Para o publicador, a política registrada é a reentrega periódica pela outbox. Uma espera progressiva só entra na documentação se for implementada e testada.

*(Nota: O padrão Circuit Breaker foi avaliado, mas será considerado apenas se um teste de indisponibilidade do broker sob carga demonstrar que as retentativas consomem recursos do publicador a ponto de afetar o registro. Sua adoção está condicionada ao teste de indisponibilidade sob carga, como registrado na ADR2).*

### 2.4 Idempotência e Dead Letter Queue (DLQ)
- **O que é:** A Consolidação usa o **ID do evento** para deduplicação e o **ID do lançamento** para rastreabilidade. A verificação usa uma restrição de unicidade no banco. A atualização do movimento líquido e o registro do ID processado ocorrem na mesma transação. A confirmação à fila vem após o commit.
  - Caso uma mensagem falhe repetidamente no processamento, ela é movida para uma **Dead Letter Queue (DLQ)**. A equipe de operação é alertada, corrige o problema e autoriza o reenvio, preservando o ID original do evento.
- **Benefício:** A idempotência garante que o efeito de cada evento seja único. A DLQ permite que o processamento das demais mensagens continue, embora o movimento líquido da data afetada possa ficar incompleto até o evento ser corrigido e reaplicado. O teste deve confirmar que, após o reenvio, o valor é corrigido uma única vez.

### 2.5 Consulta e Exportação (RNF-02, RNF-03 e RF13)
- **Consulta do movimento líquido:** O movimento líquido diário é **pré-calculado** e armazenado em uma tabela no banco de Consolidação. A consulta lê essa tabela.
- **Exportação CSV:** O serviço de Lançamentos gera o CSV do período a partir dos próprios lançamentos. O arquivo usa **ponto e vírgula** como separador e tem a coluna `tipo_registro`:
  - linhas `consolidado`: uma por data de referência, com créditos, débitos e movimento líquido (créditos menos débitos) daquela data;
  - linhas `detalhe`: uma por lançamento do período.
  As duas partes são geradas a partir da mesma leitura dos lançamentos, então são consistentes entre si.
- **Relação entre as duas consultas:** O CSV pode incluir lançamentos que ainda não chegaram à projeção da Consolidação. Por isso, o movimento líquido consultado e o consolidado do CSV podem diferir enquanto a projeção estiver defasada. Para comparar os resultados, deve-se usar a mesma referência de atualização.
- **Benefício:** O pré-cálculo reduz o trabalho por consulta. O atendimento ao pico será verificado pelo teste de carga. O teste envia **50 consultas válidas por segundo durante 5 minutos. Pelo menos 14.250 das 15.000 consultas devem retornar o valor correto em até 2 segundos.**

## 3. Temas Transversais (Csn)

| Capacidade | Tratamento na solução |
|---|---|
| **Csn-01 · Segurança** | Autenticação via API Gateway, autorização por operação nos serviços e TLS nas comunicações externas. Armazenamento e backups com criptografia em repouso. |
| **Csn-02 · Auditoria** | A criação bem-sucedida grava a conta que registrou o lançamento e o horário do registro, junto à chave de idempotência. Alterações e exclusões ficam fora do MVP. |
| **Csn-03 · Alta Disponibilidade e Resiliência** | Serviços sem estado (_stateless_), prontos para escalar horizontalmente. No MVP1, a fila é uma fila durável clássica em um único nó, sem replicação entre nós (ADR2), e a indisponibilidade desse nó é aceita nessa etapa. A replicação da fila fica para o MVP2 como exigência da implantação de referência, e sua evidência permanece aberta até a validação. A continuidade do registro é verificada com apenas a Consolidação indisponível. |
| **Csn-04 · Recuperação** | Na retomada, a Consolidação consome os eventos pendentes. A reconstrução da projeção estabelece um **ponto de corte consistente**. A nova projeção deve associar os IDs já incorporados (ou usar uma posição de origem compatível com o recorte) para não reaplicar eventos já processados. |
| **Csn-05 · Observabilidade** | **Teste de carga:** mais de 5% de falhas reprova o cenário. **Em operação:** monitoramento da idade da pendência mais antiga na outbox e na fila, além da quantidade de mensagens (dado complementar). O alerta deve ter um limite de idade e tempo de permanência definidos. A equipe de operação é quem recebe o aviso. |
| **Csn-06 · Integração** | O contrato da API HTTP (rotas em `/api/v1`, códigos de resposta e formato das mensagens) é mantido estável entre as versões. A comunicação entre Lançamentos e Consolidação ocorre por eventos com identificador único, conforme a ADR2. A exportação CSV não pertence a esta capacidade: é tratada em Cn-01 e descrita na seção 2.5. |

## 4. Rastreabilidade das decisões

As decisões vigentes estão nas ADRs do projeto. Esta tabela mostra onde cada tema de arquitetura está registrado.

| Tema | Onde está registrado | Situação |
|---|---|---|
| Banco de dados de Lançamentos | ADR5 (PostgreSQL, transação única com JdbcTemplate) | Vigente |
| Banco de dados da Consolidação | ADR5 deve citar também o PostgreSQL do Saldo (porta 5433) | Vigente, após ajuste na ADR5 |
| Fila, replicação e DLQ | ADR2 (RabbitMQ com fila durável clássica no MVP1, Pub/Sub no MVP2, um nó) | Vigente. Replicação fica para o MVP2 |
| Deduplicação (ID do evento como chave única) | ADR2 e spec 05, com o consumidor idempotente | Vigente, após inclusão do mecanismo na ADR2 |
| Retry | ADR2 para o consumidor (três tentativas, 5 s e 15 s); reentrega periódica pela outbox para o publicador | Vigente |
| Circuit Breaker | ADR2 | Não adotado no MVP1, condicionado ao teste de indisponibilidade sob carga |
| CSV de movimento líquido | RF13 e QA9 (contrato), seção 2.5 desta arquitetura (implementação) | Decidido |
| Reconstrução da projeção | ADR3 | Proposto, fora do MVP1 |

**Questões abertas:**
- Evidência de disponibilidade na implantação de referência (replicação da fila no MVP2).
- Coordenação da reconstrução sob demanda (ADR3).
- Adoção do circuit breaker, se o teste de indisponibilidade sob carga demonstrar necessidade.

## 5. Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | Criação do documento | Arquitetura |
| 14/12/2026 | Exportação CSV atribuída ao serviço de Lançamentos, com separador ponto e vírgula e as linhas `consolidado` e `detalhe` conforme o código. Csn-06 e seção 2.5 ajustados. Seção 2.3 ajustada ao que está registrado (reentrega pela outbox). Csn-03 alinhado à ADR2 (replicação no MVP2). Seção 4 substituída por tabela de rastreabilidade às ADRs vigentes. Csn-02 ajustado para o registro de quem criou cada lançamento. | Arquitetura |
| 14/12/2026 | Csn-06 reescrito para o contrato da API e a comunicação por eventos, conforme o escopo de Csn-06 no arquivo de capacidades. A exportação CSV permanece em Cn-01 e na seção 2.5. | Arquitetura |
