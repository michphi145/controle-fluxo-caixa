# ADR-002. Canal de entrega das movimentações

> **Status:** vigente. Ver [índice de decisões](../INDICE.md).
> **Aplicação:** em uso (MVP1).
> **Critérios:** Ct-02, Ct-05.
> **Relaciona-se com:** ADR-001, ADR-003 e spec 05 (mensageria).

## Contexto

O saldo diário precisa ser atualizado a partir dos lançamentos registrados. A entrega pode ser feita por diferentes canais, com trade-offs de complexidade, garantia e recuperação.

## Decisão

Adotar **RabbitMQ no MVP1** e **Pub/Sub no MVP2**, com o mesmo contrato de evento (spec 05). O publicador roda em processo separado, com uma instância no MVP1. A política de consumo depende do ambiente. No MVP1, o consumo tenta três vezes (5 s e 15 s entre tentativas) e depois encaminha à DLQ com o `id` original. No MVP2, a assinatura do Pub/Sub usa `maxDeliveryAttempts = 5`, e a política de retentativa efetiva é registrada na ficha de implantação. O aceite do MVP2 exige a chegada ao tópico de falhas, sem exigir cinco entregas exatas nem a cadência do RabbitMQ. Falha de publicação mantém o evento pendente na outbox.

**Comportamento existente no publicador (MVP1).** A revisão do código em `servicos/lancamentos/.../publicacao/` encontrou: lotes de até 100 eventos elegíveis (`caixa.publicador.lote`); publicação com confirmação do RabbitMQ e flag `mandatory`; `publicado_em` gravado só após a confirmação positiva do broker e desde que a mensagem não tenha sido devolvida por falta de rota (a flag `mandatory` permite detectar a devolução; a confirmação, sozinha, não prova o roteamento). Se o processo cair entre a confirmação e a gravação, o evento pode ser reenviado. O consumidor preserva o efeito único pelo ID do evento.

**Proposta, ainda não adotada: limite da fila principal no MVP1.** Usar `max-length` com `overflow` `reject-publish` na fila `consolidacao.movimentacoes`. Na versão 3.13, o limite conta mensagens prontas para entrega; mensagens entregues e aguardando confirmação do consumidor ficam fora dele ([documentação do RabbitMQ 3.13](https://www.rabbitmq.com/docs/3.13/maxlength)). Com a fila cheia, o publicador recebe a recusa e mantém `publicado_em` nulo. O valor do limite de operação depende da medição do volume acumulado, do espaço disponível e do tempo de recuperação. Enquanto isso, o ensaio de saturação do F2 (roteiro dos cenários F2 e F4) usa um limite baixo, só para teste.

**Dimensionamento do MVP1.** Adotamos um nó RabbitMQ, uma fila clássica durável, um publicador e um consumidor. Essa configuração será avaliada com o volume de referência de gravações, medindo a vazão de publicação e de consumo, o pico de mensagens pendentes durante uma interrupção e o tempo para reduzir esse acúmulo após a retomada, com novos lançamentos chegando. O limite baixo do ensaio verifica a recusa e a recuperação. O limite de operação será definido a partir da medição. A expansão do broker fica como opção de evolução, caso a medição identifique o broker como gargalo. O volume de 50 lançamentos por segundo é meta de teste de gravação, não volume observado nem exigência do case. A referência de 20 ms por evento é diagnóstica: com um evento por vez, cabe em média esse tempo a todo o ciclo de publicação, incluindo confirmação e atualização da outbox.

O **feed por cursor** foi executado localmente (FeedTest com 11 testes) e **não foi adotado**. Ele fica registrado como alternativa validada.

## Alternativas avaliadas

| Alternativa | Avaliação |
|---|---|
| **Feed por cursor** | Recomendado para o MVP na avaliação inicial. Há um único consumidor, e a outbox já preserva o que precisa ser entregue. A aplicação assume a ordenação, a leitura e a retomada. |
| **RabbitMQ com fila durável clássica e DLQ** | Adotado no MVP1. Um publicador entrega os eventos da outbox ao broker. A DLQ permite tratar uma pendência enquanto as demais mensagens seguem. |
| **RabbitMQ com fila quorum** | Alternativa avaliada. A fila quorum oferece replicação entre nós, mas exige mais de um nó para ter ganho real. No ambiente atual (um único nó), não traz vantagem. Fica como opção para um ambiente com múltiplos nós. |
| **Kafka** | Descartado nesta versão. Há um único consumidor, a reconstrução parte dos lançamentos oficiais e a operação de um log de eventos dedicado acrescenta custo para o escopo atual. |

*(A tabela acima é uma comparação histórica. A decisão atual é RabbitMQ com fila durável clássica no MVP1 e Pub/Sub no MVP2.)*

## Consequências

- O registro depende apenas do PostgreSQL de Lançamentos, não do canal.
- Se o canal cair, o evento fica pendente na outbox e segue na próxima tentativa.
- O consumidor precisa ser idempotente (spec 03 e spec 05).
- A DLQ exige um procedimento operacional de reenvio.
- No Pub/Sub, a contagem de entregas e o encaminhamento ao tópico de falhas são de melhor esforço. A verificação do F4 no MVP2 comprova a chegada ao tópico de falhas e o efeito único do reenvio, não a contagem exata de entregas.
- No MVP2, o reenvio das mensagens do tópico de falhas é manual, feito pela equipe de operação com identidade técnica dedicada, e preserva o `id` do contrato. A ficha do F4 registra quem executou, a identidade usada e os recursos acessados.
- A fila durável clássica não tem replicação entre nós. A indisponibilidade do nó interrompe a mensageria, o que é aceito no MVP1.
- **Instância única do publicador:** a decisão de operar com uma única instância, com deduplicação no consumidor para cobrir o risco residual de duplicidade, está registrada na spec 05 (seção "Decisão: instância única do publicador").

## Deduplicação no consumidor

O ID do evento é a chave de efeito único. O consumidor grava esse ID em uma tabela de eventos processados e aplica o efeito na projeção na mesma transação. O efeito só é aplicado quando o registro do ID é novo. Uma reentrega do mesmo evento, seja por falha entre a confirmação e a gravação de `publicado_em`, seja por reenvio da DLQ, não altera o valor. A especificação está na spec 05.

## Histórico

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | Criação do documento | Arquitetura |
| 12/12/2026 | Decisão final: RabbitMQ com fila durável clássica no MVP1, Pub/Sub no MVP2. Feed por cursor registrado como alternativa validada. Quorum como alternativa futura. Referência à instância única adicionada. | Arquitetura |
| 12/12/2026 | Política de consumo por ambiente: três tentativas no RabbitMQ (MVP1), e `maxDeliveryAttempts = 5` no Pub/Sub (MVP2), com aceite pela chegada ao tópico de falhas. | Arquitetura |
| 12/12/2026 | Reenvio manual da mensagem do tópico de falhas no MVP2, com identidade técnica dedicada e `id` do contrato preservado. | Arquitetura |
| 13/12/2026 | Registro do comportamento existente do publicador: lotes, confirmação, `mandatory` e `publicado_em` após confirmação. Limites de capacidade da outbox e do `max-length` seguem em aberto. | Revisão de código |
| 14/12/2026 | Status ajustado para vigente, com aplicação em uso, e critérios Ct citados. Limite da fila mantido como proposta não adotada. | Arquitetura |
| 14/12/2026 | Arquivo renomeado conforme a nomenclatura. Cabeçalho, status e referências atualizados. | Arquitetura |
