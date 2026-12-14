# Arquitetura de Dados — Controle de Caixa

**Descrição:** Descreve os bancos de dados da solução, as tabelas e as regras de integridade em vigor após as migrações, a relação entre os serviços pelo evento e as regras de evolução do esquema.

Responsável: Arquitetura
Status: vigente
Revisado em: 14/12/2026

## 1. Bancos e donos

| Banco | Dono | Instância local | Tabelas |
|---|---|---|---|
| `lancamentos` | Serviço de Lançamentos | PostgreSQL 16, porta 5432 | `lancamento`, `idempotencia`, `evento_outbox` |
| `saldo` | Serviço de Consolidação (Saldo diário) | PostgreSQL 16, porta 5433 | `projecao_diaria`, `eventos_processados` |

Cada serviço grava somente no próprio banco. A Consolidação recebe os lançamentos pelo evento e não lê o banco de Lançamentos. Nenhum serviço usa o banco do outro.

No MVP2, os dois bancos ficam em uma instância Cloud SQL com bases lógicas separadas (ver plano de transição, seção 2).

## 2. Banco de Lançamentos

### 2.1 Tabela `lancamento`

| Coluna | Tipo | Restrições |
|---|---|---|
| `id` | UUID | chave primária |
| `tipo` | VARCHAR(10) | obrigatória; valores `CREDITO` ou `DEBITO` |
| `descricao` | VARCHAR(200) | obrigatória |
| `valor_centavos` | BIGINT | obrigatório; maior que zero |
| `data_referencia` | DATE | obrigatória |
| `registrado_em` | TIMESTAMPTZ | obrigatória |

Valores monetários ficam em centavos inteiros (RNF-10). Um lançamento não é alterado depois de gravado (RNF-11).

### 2.2 Tabela `idempotencia`

| Coluna | Tipo | Restrições |
|---|---|---|
| `estabelecimento` | VARCHAR(64) | parte da chave primária |
| `chave` | VARCHAR(128) | parte da chave primária |
| `conta` | VARCHAR(64) | obrigatória; conta que registrou, usada para auditoria |
| `hash_requisicao` | CHAR(64) | obrigatória; compara o conteúdo da repetição |
| `lancamento_id` | UUID | obrigatória, única na prática; referencia `lancamento.id` |
| `criado_em` | TIMESTAMPTZ | obrigatória |

- Chave primária: `(estabelecimento, chave)`. A chave de idempotência é escopada pelo estabelecimento, não pela conta.
- A relação com `lancamento` é `DEFERRABLE INITIALLY DEFERRED`, para que lançamento e chave sejam gravados na mesma transação.
- O campo `registradoPor` da API vem de `conta`. Ele não existe na tabela `lancamento`.

### 2.3 Tabela `evento_outbox`

| Coluna | Tipo | Restrições |
|---|---|---|
| `id` | UUID | chave primária; é o ID do evento |
| `lancamento_id` | UUID | obrigatória, única; referencia `lancamento.id` |
| `criado_em` | TIMESTAMPTZ | obrigatória |
| `publicado_em` | TIMESTAMPTZ | nula até a confirmação do broker |
| `tentativas` | INTEGER | padrão zero; não negativa |
| `proxima_tentativa_em` | TIMESTAMPTZ | nula ou data para a próxima tentativa |
| `ultimo_erro` | TEXT | nulo |

- Índice parcial `idx_evento_outbox_pendente` sobre `criado_em`, somente para eventos com `publicado_em` nulo. Ele sustenta a busca dos pendentes.
- O ID do evento é o mesmo nas reentregas (ADR-002).

### 2.4 Tabela removida

A tabela `contador_feed` e a coluna `posicao` de `evento_outbox` foram criadas na V3 e removidas na V4, porque o feed por cursor não foi adotado (ADR-002).

## 3. Banco de Saldo (Consolidação)

### 3.1 Tabela `projecao_diaria`

| Coluna | Tipo | Restrições |
|---|---|---|
| `data` | DATE | chave primária; data de referência |
| `creditos_centavos` | BIGINT | padrão zero; não negativa |
| `debitos_centavos` | BIGINT | padrão zero; não negativa |

O movimento líquido da data é `creditos_centavos` menos `debitos_centavos`. A tabela não guarda saldo de abertura nem fechamento, porque cada data é apurada de forma independente (RN-05).

### 3.2 Tabela `eventos_processados`

| Coluna | Tipo | Restrições |
|---|---|---|
| `evento_id` | UUID | chave primária; ID do evento da outbox |
| `aplicado_em` | TIMESTAMPTZ | padrão agora |

O efeito de um evento é único porque o registro do ID e a atualização da projeção acontecem na mesma transação. Uma reentrega do mesmo ID não altera o valor (RNF-06, ADR-002).

### 3.3 Tabelas removidas

`cursor_feed` e `controle_atualizador` foram removidas na V3, junto com o feed e a pausa do atualizador. A coluna `posicao` de `eventos_processados` foi removida na V2.

## 4. Evento entre os serviços

O evento `LancamentoCriado` é publicado pela outbox do Lançamentos e consumido pelo Saldo. O formato está no schema da spec 05 (`evento-lancamento.schema.json`). O campo `id` do evento é o `id` da `evento_outbox` e a chave de efeito único no consumidor.

## 5. Retenção

Não há expurgo automático de lançamentos no MVP (DC-04). O histórico oficial sustenta a reconstrução do movimento líquido.

## 6. Regras de evolução do esquema

- As migrações do Lançamentos (V1 a V5) e do Saldo (V1 a V3) não são alteradas até o fim do projeto. Alterar uma migração já aplicada muda o checksum do Flyway e quebra a validação em bancos existentes.
- Mudanças futuras entram como novas migrações, com número seguinte.
- Antes de ligar o publicador sobre uma base reaproveitada, é preciso decidir o tratamento dos eventos já existentes. Pela V5, eventos antigos ficam com `publicado_em` nulo e seriam reenviados na primeira execução do publicador. Essa decisão é pendente.

## 7. Pendências conhecidas

- **Comentário da V1 do Saldo:** diz que abertura e fechamento são derivados na leitura. Não existe esse cálculo no código. Corrigir somente depois da banca, junto com a próxima migração.
- **Tratamento dos eventos pendentes da base reaproveitada:** definir antes de ligar o publicador (seção 6).

## 8. Decisões e benefícios

Cada decisão abaixo tem o benefício que justifica o caminho, a fonte que a registra e o custo que aceitamos.

### 8.1 Um banco por serviço

- **Benefício:** a Consolidação pode cair ou atrasar sem impedir o registro de lançamentos. Os dois serviços evoluem o esquema sem depender um do outro.
- **Fonte:** ADR-001 (separação entre registro e saldo) e RNF-01.
- **Custo aceito:** no MVP2, os dois bancos dividem uma instância Cloud SQL, o que é um ponto comum de falha. A separação física fica condicionada à medição de carga.

### 8.2 Transação única com PostgreSQL

- **Benefício:** lançamento, chave de idempotência e evento da outbox são gravados juntos. Não existe lançamento confirmado sem evento, nem evento sem lançamento.
- **Fonte:** ADR-005 (persistência transacional) e RNF-04.
- **Custo aceito:** o SQL da outbox e das chaves é escrito à mão, sem ORM. A ADR registra essa escolha como controle explícito das gravações.

### 8.3 Outbox com estado de publicação

- **Benefício:** o evento sobrevive a uma queda do broker e é reenviado a partir do próprio banco. O índice parcial sobre os pendentes mantém a busca rápida, mesmo com o histórico crescendo.
- **Fonte:** ADR-002 (canal de entrega) e a migração V5.
- **Custo aceito:** a tabela cresce com os eventos publicados, porque não há expurgo no MVP.

### 8.4 Idempotência escopada pelo estabelecimento

- **Benefício:** uma repetição da mesma solicitação não cria novo lançamento, e a conta que registrou fica só para auditoria. A chave não depende de quem faz a chamada.
- **Fonte:** migração V2 de Lançamentos, spec 01 e RNF-06.
- **Custo aceito:** a chave precisa ser única dentro do estabelecimento. Duas contas diferentes que usem a mesma chave no mesmo estabelecimento recebem a resposta original.

### 8.5 Efeito único pelo ID do evento

- **Benefício:** uma reentrega não altera o valor apurado. O consumo depende só da fila, sem posição de feed, o que simplifica o consumidor.
- **Fonte:** migrações V1 e V2 do Saldo, ADR-002 e RNF-06.
- **Custo aceito:** o registro de eventos processados cresce com o histórico. Não há expurgo no MVP.

### 8.6 Projeção sem saldo de abertura

- **Benefício:** cada data é apurada de forma independente. Uma correção retroativa afeta só o dia alterado, e a reconstrução não depende de cadeia de saldos anteriores.
- **Fonte:** P5, RN-05, RF-06 e ADR-003.
- **Custo aceito:** o sistema não mostra o saldo acumulado do caixa. Se a banca pedir esse valor, ele precisa ser uma decisão nova.

### 8.7 Sem expurgo no MVP

- **Benefício:** o histórico oficial completo sustenta a reconstrução do movimento líquido a partir do zero.
- **Fonte:** DC-04 e RF-10.
- **Custo aceito:** o armazenamento cresce sem limite no MVP.

### 8.8 Valores em centavos inteiros

- **Benefício:** somas e diferenças são exatas, sem erro de ponto flutuante.
- **Fonte:** RNF-10 e P2.
- **Custo aceito:** quem consome a API precisa converter centavos para reais na apresentação.

### 8.9 Migrações imutáveis

- **Benefício:** o Flyway valida o checksum e não aceita uma migração alterada em banco já existente. O histórico de esquema fica confiável para a banca.
- **Fonte:** regra da seção 6 deste documento.
- **Custo aceito:** comentários incorretos nas migrações já aplicadas (como o da V1 do Saldo) só são corrigidos depois do fim do projeto.

## 9. Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 14/12/2026 | Criação do documento, com o esquema após as migrações V1 a V5 do Lançamentos e V1 a V3 do Saldo. Inclusão das decisões e benefícios (seção 8). Retirada a decisão sobre o feed por cursor, que deixou de ser justificativa de arquitetura. | Arquitetura |
