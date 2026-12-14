# Plano de Transição — Controle de Caixa

**Descrição:** Define o que muda entre os incrementos (MVP1 → MVP2), as pré-condições, os critérios de saída e o que fica obsoleto ao fim da transição.
**Responsável:** Arquitetura
**Status:** vigente
**Revisado em:** 14/12/2026

## 1. Visão geral

O **MVP1** comprova a continuidade do caixa e a atualização do movimento líquido no ambiente local. O **MVP2** repete os mesmos cenários no Google Cloud e acrescenta a verificação da borda, dos alertas e da escala de consulta.

O escopo desta versão usa **movimento líquido diário**, calculado como créditos menos débitos por data de referência. A exportação é em CSV. O aceite de carga segue a especificação do case, com 50 consultas por segundo e resposta correta em até 2 segundos.

## 2. Desenho por ambiente

| Parte | MVP1 local | MVP2 no Google Cloud |
|---|---|---|
| Aplicação | Serviços Java e Spring Boot em Docker Compose. Organização enxuta em domínio, aplicação e adaptadores. | Lançamentos e Consolidação no Cloud Run. Reaproveitar regras de negócio e testes. |
| Publicação | Publicador ativo em processo separado, com adaptador RabbitMQ. | Publicador ativo em contêiner dedicado no Cloud Run, com CPU disponível entre requisições e uma instância mínima durante os ensaios. Adaptador Pub/Sub. |
| Consumo | Listener RabbitMQ e DLQ local. | Assinatura push autenticada do Pub/Sub e tópico de mensagens com falha persistente, com assinatura operacional. |
| Dados | Duas instâncias PostgreSQL locais, uma por serviço: Lançamentos na porta 5432 e Saldo diário na porta 5433, com credenciais separadas. | Uma instância Cloud SQL PostgreSQL com a mesma separação lógica e credenciais no Secret Manager. |
| Tela do caixa | Página estática servida pelo Nginx, com HTTP Basic local. | A mesma tela roda no notebook e usa o API Gateway HTTPS com token do usuário. Configurar CORS para a origem local. |
| Operação | Logs, painel local do RabbitMQ e resultados de JUnit e k6. | Cloud Logging e Cloud Monitoring, com alertas de atraso e falha persistente. |

O registro confirma após gravar lançamento e evento. O publicador funciona continuamente durante a operação do MVP. O desenho dispensa Cloud Scheduler e BFF. A instância compartilhada de banco mantém um ponto comum de falha. A demonstração de continuidade interrompe apenas a Consolidação ou a publicação.

### 2.1 Criptografia

No MVP1 local, o armazenamento do PostgreSQL e os volumes do Docker não são criptografados em repouso. A comunicação ocorre em HTTP dentro do ambiente local, com HTTP Basic na borda. Esse é um limite conhecido e aceito nessa etapa.

No MVP2, o requisito de criptografia do RNF-05 é atendido assim: o Cloud SQL criptografa os dados em repouso, incluindo os backups automáticos, com a chave padrão gerenciada pelo Google. O tráfego externo entra somente por HTTPS, pelo API Gateway. Dentro do Cloud Run, a comunicação com o Cloud SQL e com o Pub/Sub usa os canais cifrados do Google Cloud. Credenciais ficam no Secret Manager e não aparecem em logs, em arquivos do repositório nem em mensagens.

## 3. MVP1. Implementação local

| Ordem | Entrega | Critério de conclusão |
|---|---|---|
| **1. Fixar a base de Lançamentos** | Rodar a suíte existente, alinhar spec e OpenAPI ao código e confirmar as regras de data e idempotência aplicáveis. Remover credenciais padrão do código e fornecer configuração local sem segredos versionados. | Registro e listagem funcionam. Repetição preserva a resposta original. A conta de consulta lista e tem a tentativa de registro recusada sem criar uma linha. |
| **2. Completar a outbox e publicar no RabbitMQ** | Criar nova migração para acompanhar pendências e retentativas. Preservar o ID do evento. Configurar confirmação de publicação, verificação de roteamento e timeout. Evento não publicado permanece na outbox e é reenviado no ciclo seguinte do publicador. Inicialmente usar um publicador ativo. | Ao parar o broker, o registro continua confirmado e o evento fica pendente na outbox. Ao retomar, o evento é publicado. Uma falha antes do commit do registro desfaz lançamento e evento. |
| **3. Entregar Consolidação** | Criar projeção por data de referência, registro de eventos aplicados e atualização na mesma transação. Confirmar ao broker após o commit. Configurar tentativas limitadas, DLQ e reenvio com o ID original. | Reentregar após o commit preserva o valor. Uma mensagem com falha persistente chega à DLQ. Depois da correção e do reenvio, o valor é aplicado uma única vez. |
| **4. Entregar tela e CSV** | Servir a tela pelo Nginx com chamadas independentes de registro, listagem e consulta do movimento líquido. Na exportação, usar o mesmo recorte do histórico para totais e detalhes, distinguindo as linhas por `tipo_registro`. | Com Consolidação parada, a tela lista lançamentos, aceita novo registro e informa a indisponibilidade do movimento líquido. Após a retomada, mostra o valor correto. Os totais do CSV batem com os detalhes por data. |
| **5. Fechar a evidência local** | Executar os testes de integração e o roteiro de falha. Registrar versão, comandos, resultados e limitações no documento 04. | O Compose sobe de forma reproduzível e outra pessoa consegue repetir a demonstração. A suíte executada aparece na evidência. |

### 3.1 Roteiro mínimo de falha e retomada

Em uma data de teste sem movimentações, registrar um crédito de R$ 100 e conferir o movimento líquido. Parar apenas Consolidação. Registrar um débito de R$ 40, obter `201` e localizar o lançamento enquanto a consulta está indisponível. Retomar Consolidação. O movimento líquido deve chegar a **R$ 60**. Reentregar o evento do débito e conferir que o valor permanece em R$ 60. Em um ensaio separado, parar a publicação ou o broker e verificar a pendência na outbox.

### 3.2 Observabilidade local (MVP1)

Os serviços registram logs com o ID do lançamento e o ID do evento em cada passagem pela outbox, pelo publicador e pelo consumidor, de modo que um lançamento possa ser acompanhado do registro até o efeito na projeção. O painel de gerenciamento do RabbitMQ mostra o estado das filas e da DLQ.

A idade do evento pendente mais antigo na outbox é medida por consulta direta ao banco de Lançamentos, sem alerta automático. Essa medição é o dado usado no ensaio de falha da seção 3.1 para verificar a pendência durante a interrupção do broker.

O MVP1 não tem alerta de atraso. O alerta com limite de idade e tempo de permanência é entregue no MVP2, na seção 4.

### 3.3 Recuperação local (MVP1)

O MVP1 não tem cópia de segurança do banco. A recuperação é demonstrada pelo roteiro da seção 3.1: a retomada da Consolidação aplica os eventos pendentes da fila, e a reentrega não altera o valor já apurado. A falha persistente é isolada na DLQ e reaplicada com o ID original. A reconstrução completa da projeção a partir do histórico fica para o MVP2, por depender da decisão da ADR3.

## 4. MVP2. Implantação gerenciada no Google Cloud

| Ordem | Entrega | Critério de conclusão |
|---|---|---|
| **1. Preparar os recursos** | Criar ambiente de teste em Iowa, com Cloud SQL e duas bases, API Gateway, tópico e assinatura Pub/Sub, tópico de falhas e Secret Manager. Configurar identidades distintas para a borda, o publicador e o push. Configurar criptografia em repouso no Cloud SQL, incluindo os backups automáticos, e HTTPS obrigatório no tráfego externo, pelo API Gateway. | Cada identidade acessa apenas os recursos necessários. Os serviços Cloud Run exigem autenticação para invocação direta. O tráfego externo responde somente por HTTPS. A configuração do Cloud SQL e dos backups mostra criptografia em repouso, com o estado exportado como evidência (RNF-05). |
| **2. Implantar os processos e ligar o fluxo** | Publicar as imagens de Lançamentos, Consolidação e do publicador ativo. Ligar os adaptadores Pub/Sub à mesma regra usada no MVP1. Manter o publicador ativo durante as sessões de teste. | A publicação confirma a entrega ao broker. O push autorizado aplica a movimentação e é confirmado só depois do commit. Um chamador sem permissão para a rota de consumo tem a operação recusada. |
| **3. Ligar a tela local à GCP** | Configurar a URL do Gateway e login por token. Usar a URL HTTPS padrão do Gateway e autorizar apenas a origem local da tela para a demo. | Sem credencial válida, a API de negócio retorna `401`. A conta de consulta lista e recebe `403` ao registrar. A identidade do caixa não invoca diretamente os serviços internos. |
| **4. Operação e recuperação** | Correlacionar logs pelos IDs de lançamento e evento. Acompanhar pendências na outbox e na assinatura, DLQ, taxa de sucesso e latência. Configurar o alerta de atraso: o Cloud Monitoring avisa a operação quando a pendência mais antiga ultrapassar **limite de idade de 300 segundos (5 minutos)** por **10 minutos**. Há dois sinais: a idade do evento mais antigo na outbox e a idade da mensagem mais antiga não confirmada na assinatura do Pub/Sub. A quantidade de mensagens pendentes é dado complementar, sem alerta próprio. Configurar também os backups automáticos do Cloud SQL, com retenção de **7 dias** e recuperação point-in-time habilitada, com janela de **7 dias**. Uma vez por ensaio, restaurar o backup em uma instância temporária separada do ambiente de teste e reconstruir a projeção a partir do histórico. | A falha gera evidência observável e a retomada corrige o movimento líquido. Provocada uma interrupção da Consolidação, o alerta dispara no tempo definido e a operação é avisada. Depois da retomada, o alerta se resolve no mesmo intervalo de verificação. A restauração tem o mesmo total de lançamentos e o mesmo movimento líquido por data que a origem no ponto de corte, e a instância temporária é removida ao fim do ensaio. A reentrega após a reconstrução não altera o valor. O objetivo de tempo de recuperação de **60 minutos** e a perda máxima aceita de **15 minutos** são registrados no documento 04. |
| **5. Medir carga e escala** | Executar k6 de fora da GCP, usando a mesma rota HTTPS, massa de dados e banco nas rodadas. Registrar resultados junto com instâncias do Cloud Run e conexões ao Cloud SQL. | O aceite de 50 consultas/s é medido e a folga de 10% fica documentada. O ganho horizontal só é declarado se instâncias adicionais realmente atenderem a carga e houver melhora mensurável. |

### 4.1 Testes de carga e atualização

| Rodada | Configuração | Carga |
|---|---|---|
| Antes | Consolidação com limite de uma instância | 50 consultas/s por 5 minutos, com 15.000 consultas previstas. |
| Depois | Consolidação com limite de até três instâncias e os mesmos recursos por instância | Mesma carga e massa de dados da rodada anterior. |
| Depois +10% | Mesma configuração da rodada Depois | 55 consultas/s por 5 minutos, com 16.500 consultas previstas. |

No pico do case, pelo menos **14.250 das 15.000 consultas** devem retornar o valor esperado em até **2 segundos**. Erro, timeout e valor incorreto contam como falha. A rodada de **55 consultas/s** demonstra folga e é registrada separadamente. Rodar também um ensaio curto de consultas com gravações concorrentes para verificar o impacto no banco compartilhado.

A atualização do consolidado é medida em outro teste, da confirmação do lançamento até seu efeito aparecer na consulta. Adotar **p95 de até 5 segundos como meta inicial a validar**, com o publicador ativo. O atraso de propagação e a latência da consulta são medições distintas.

## 5. Entrega, evidências e custo

- **QA enxuto.** Usar JUnit e Testcontainers para transações, autorização e reentrega. Usar k6 para carga. Guardar os relatórios brutos e consolidar manualmente no 04 por versão e ambiente, indicando o que foi aprovado, reprovado ou segue sem execução.
- **Garantias acompanhadas.** Manter como verificações repetíveis a continuidade do registro e o efeito único de uma reentrega. A falha de commit, a DLQ e a restauração têm roteiros próprios.
- **MVP1.** R$ 0 de desembolso adicional de infraestrutura, considerando uma máquina com Docker disponível. O broker local tem um nó.
- **MVP2.** Referência já calculada de **R$ 11 a R$ 14 no mês da demo**, com banco e publicador ativos por 8 horas, 10 GiB de SSD e um ensaio pequeno de restauração. O intervalo depende da franquia do publicador. A estimativa pressupõe que os demais serviços caibam nas franquias aplicáveis e exclui tributos e tráfego excedente.
- **Encerramento das sessões.** Desligar o Cloud SQL e retirar a instância mínima do publicador ao fim dos ensaios. O armazenamento mantido continua cobrando. Registrar consumo observado e comparar o custo da configuração que cumpriu o aceite.

O Circuit Breaker e a separação física dos bancos permanecem decisões condicionadas à medição. Avaliar o disjuntor se as tentativas sob falha do broker afetarem o registro. Avaliar a separação física se a carga de leitura ou uma falha no banco de Consolidação exigir isolamento adicional.

## 6. Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | Criação do documento. | Arquitetura |
| 12/12/2026 | Plano unificado de MVP1 e MVP2. Critérios de conclusão e evidências. | Arquitetura |
| 14/12/2026 | Dados do MVP1 ajustados para duas instâncias locais (portas 5432 e 5433), conforme o ambiente. Publicação do passo 2 alinhada à reentrega pela outbox, sem espera progressiva não comprovada. RNF-05 (criptografia em repouso, backups cifrados e TLS externo) incluído no passo 1 do MVP2. Seções 2.1 (criptografia), 3.2 (observabilidade local), 3.3 (recuperação local) e passo 4 do MVP2 (alerta de atraso e backup/restauração) incluídas. Valores definidos: alerta de 300 segundos por 10 minutos, backups com 7 dias de retenção e point-in-time de 7 dias, recuperação em 60 minutos e perda máxima de 15 minutos. Chave padrão do Google para o Cloud SQL. | Arquitetura |
