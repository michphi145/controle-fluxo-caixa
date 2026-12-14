# 03. Arquitetura-alvo

A solução divide a operação de um único estabelecimento entre **Lançamentos**, que mantém o histórico oficial, e **Saldo diário**, que apura e disponibiliza o fechamento. A condição de continuidade do registro está em **Arquitetura da solução**.

Essa divisão segue o **documento 01 (Capacidades e domínios de negócio)**. As regras e os critérios de aceite estão no **documento 02 (Requisitos e critérios de aceite)**.

Os diagramas de contexto, contêineres, componentes, classes, dados, sequências e eventos estão no [caderno de diagramas](03-diagramas-controle-de-caixa.md).

## Visão da solução

A confirmação ao caixa ocorre depois que o registro oficial e o evento são gravados na mesma transação, no **banco de dados de Lançamentos**. O evento fica na **outbox**, tabela que guarda eventos para entrega posterior. O diagrama mostra o feed por cursor, alternativa recomendada na **ADR2 (Canal de entrega das movimentações)**.

```mermaid
flowchart TB
    U["Operação do caixa"]
    O["Equipe de operação"]
    subgraph L["Serviço de Lançamentos"]
        R["API de lançamentos"]
        F["API interna de Lançamentos"]
        BL[("Banco de dados de Lançamentos")]
        R -->|"Grava lançamento e evento"| BL
        F -->|"Lê a outbox e o histórico oficial"| BL
    end
    subgraph S["Serviço de Saldo diário"]
        A["Atualização e reconstrução"]
        C["API de consulta"]
        BS[("Banco de dados de Saldo diário")]
        A -->|"Atualiza a projeção e o cursor"| BS
        C -->|"Lê a projeção ativa"| BS
    end
    U -->|"HTTPS pela internet"| E["Entrada das APIs de negócio"]
    E -->|"Registra, lista ou estorna"| R
    E -->|"Consulta o saldo"| C
    O -->|"Solicita a reconstrução pelo comando operacional"| A
    A -->|"Busca movimentações pelo feed ou obtém um recorte"| F
```

## Arquitetura da solução

Se o Saldo diário estiver indisponível, a operação do caixa pode continuar registrando movimentações **enquanto Lançamentos e seu banco de dados estiverem disponíveis**. O **QA1 (Serviço de saldo indisponível)** verifica essa condição.

| Padrão | Aplicação no case |
|---|---|
| **Outbox transacional** | A gravação conjunta do lançamento e do evento preserva a movimentação para entrega após uma interrupção do canal. |
| **Consumidor idempotente** | O registro do evento aplicado e a atualização do saldo ocorrem na mesma transação, preservando um único efeito financeiro em caso de reentrega. |
| **Projeção de leitura** | Uma tabela no PostgreSQL fornece valores já apurados por data. A projeção pode ser reconstruída a partir do histórico oficial. |

Saga, Event Sourcing e cache distribuído ficam fora do MVP. A recuperação consiste em aplicar as movimentações confirmadas. O histórico oficial já sustenta a reconstrução. A consulta lê a projeção diretamente no PostgreSQL. O **QA3 (Consulta na demanda de pico)** verifica se essa leitura atende à carga prevista e fornece evidência para avaliar um cache caso o banco de dados se torne o gargalo.

### Evolução sustentável

Neste case, evolução sustentável significa preservar as regras de negócio e os contratos em uso ao substituir uma ferramenta. O trabalho se concentra na configuração, nos adaptadores, que são os componentes que conectam cada tecnologia ao domínio, e nos testes das garantias afetadas. As regras de lançamento, estorno e apuração ficam no domínio. As bibliotecas e os clientes específicos de HTTP, PostgreSQL, mensageria e observabilidade ficam nos adaptadores.

- **Configuração e rotas.** Endereços, credenciais e destinos de notificação são fornecidos pela implantação. O catálogo de APIs identifica os caminhos da versão `v1` e indica quais rotas são internas. A **ADR4 (Entrada HTTPS na implantação de referência)** define a política de exposição. A verificação em cada ambiente usa os caminhos do catálogo e as regras da ADR4.
- **Observabilidade.** A instrumentação mantém as mesmas métricas e logs JSON com campos estáveis para o identificador do evento da outbox, da execução e da tentativa, conforme o fluxo. O ambiente configura o coletor e o destino. O formato de exportação depende do adaptador disponível e pode exigir uma dependência adicional.
- **Compatibilidade.** Mudanças compatíveis preservam os consumidores da `v1`. Mudanças incompatíveis exigem nova versão e migração dos consumidores. A troca do canal preserva o contrato da movimentação e o efeito único no saldo. O cursor, a ordenação e a retomada são verificados conforme o canal da ADR2.
- **Verificação por ambiente.** Os testes de contrato e de exposição recebem endereços e credenciais por configuração. O Compose e a implantação de referência usam os mesmos cenários aplicáveis. As verificações específicas do balanceador gerenciado e da rede privada são executadas na implantação de referência.

Na implantação de referência, os serviços têm bases lógicas e credenciais próprias, mas compartilham uma instância PostgreSQL. Uma falha da instância pode afetar ambos. Separá-los fisicamente exige migração de dados e validação de conexões e recuperação.

### Escalabilidade e desempenho

A carga conhecida é de **50 consultas de saldo por segundo no pico**. O **QA3 (Consulta na demanda de pico)** estabelece o aceite de **no mínimo 95% de sucesso** e mede separadamente a meta inicial de **p95 de até 300 ms**. A configuração inicial usa uma instância de cada serviço. Os perfis de escrita e o volume do histórico usados no teste devem ser registrados junto com os resultados, pois o enunciado não especifica esses valores.

| Estratégia | Decisão e critério para evoluir |
|---|---|
| **Dimensionamento vertical** | Aumentar CPU ou memória disponíveis para a instância que atingiu seu limite de recursos. Pode ser a intervenção operacional mais simples quando a medição aponta esse gargalo. Tem o limite da capacidade disponível na máquina e mantém a dependência de uma única instância. |
| **Dimensionamento horizontal** | Adicionar réplicas da API de consulta quando a aplicação saturar e o PostgreSQL tiver folga. As réplicas leem a mesma projeção e dividem o orçamento de conexões do banco. |
| **Balanceamento de carga** | A configuração inicial recebe chamadas diretamente em cada API. Quando existirem duas ou mais instâncias da API de consulta, a evolução proposta usa um balanceador interno com verificação de saúde. No **MVP local**, o **proxy reverso (Nginx)** testa a exposição das rotas. O balanceamento entre réplicas é uma verificação separada. |
| **Cache** | A leitura inicial usa a projeção no PostgreSQL. Se a medição apontar gargalo no banco e repetição de consultas, avaliar cache no Saldo diário. A atualização invalida as datas e os intervalos afetados, inclusive os dias seguintes a um retroativo. A troca da projeção descarta respostas anteriores. O cache só compensa se o teste mostrar ganho de latência e preservação do saldo correto. |

A escolha depende do componente que limita o desempenho:

- **API de consulta.** Se a API saturar e o banco tiver folga de CPU, conexões e tempo de resposta, testar a adição de réplicas no QA3.
- **PostgreSQL.** Se o banco saturar, identificar o recurso limitante e avaliar o dimensionamento vertical antes de adicionar réplicas da API. Mais instâncias podem disputar as mesmas conexões.
- **Atualizador do feed.** Se a aplicação das movimentações atrasar e o executor estiver saturado, avaliar o dimensionamento vertical do atualizador. No desenho atual, um único executor avança o cursor. Replicar a API de consulta amplia a leitura, e a propagação pelo feed permanece limitada à capacidade desse executor.

Para testar a evolução, comparar **uma e duas instâncias da API de consulta** com o mesmo volume de dados, carga de escrita e proporção de consultas por data e intervalo. Além da taxa de sucesso e do p95, registrar uso de CPU, tempo de consulta ao banco e conexões ocupadas. O ganho deve aparecer na consulta.

No cenário com balanceamento, registrar a distribuição das chamadas por instância e retirar uma réplica saudável durante a execução. Medir os erros no intervalo de retirada e verificar se o tráfego segue para a réplica disponível. O teste avalia a retirada de uma instância da API. Uma falha da VM ou do PostgreSQL compartilhado tem outro alcance.

## Arquitetura de dados

| Dado | Serviço responsável | Uso |
|---|---|---|
| **Lançamento oficial** | Lançamentos | Guarda identificador, valor em centavos inteiros, descrição, data de referência e instante do registro. A data de referência determina o dia em que a movimentação afeta o saldo. |
| **Estorno** | Lançamentos | Registra a movimentação integral de sinal oposto, na data do estorno, com vínculo ao original. O banco de dados limita a um estorno por lançamento e preserva o histórico (**RN1 a RN3**). |
| **Chave de idempotência** | Lançamentos | A chave é gravada junto com o lançamento. No MVP, seu escopo é a operação de um único estabelecimento. A separação por estabelecimento se aplica em caso de ampliação de escopo, conforme o **RNF9**. Reconhece uma solicitação repetida e preserva o resultado original (**RNF6**). |
| **Evento da outbox** | Lançamentos | Guarda o identificador do evento, o identificador do lançamento associado e os dados necessários para aplicar a movimentação. |
| **Projeção diária** | Saldo diário | Guarda abertura, total de créditos, total de débitos e fechamento por data. |
| **Eventos processados e cursor** | Saldo diário | O identificador do evento processado protege contra reentrega. No feed, o cursor registra a última posição confirmada. |
| **Controle do atualizador no perfil de teste** | Saldo diário | A tabela `controle_atualizador` guarda a chave `saldo_diario` na coluna `chave` e a flag booleana `pausado`. O atualizador lê a flag antes de cada ciclo. Uma pausa permite terminar o ciclo em andamento e impede o início do próximo. Ao observar a transição para pausado, entre ciclos, o atualizador registra `atualizador_pausado` no log estruturado, com a chave `saldo_diario` e o horário em UTC. No perfil de teste, a equipe de operação altera a flag com uma conta restrita a esse controle. |

### Contrato e apuração

O contrato de entrega informa o **identificador do evento da outbox**, o identificador do lançamento, o valor em centavos, a data de referência, o instante do registro em UTC e o tipo `crédito`, `débito` ou `estorno`. No estorno, informa também a referência ao original e o sentido do efeito no saldo. No feed, informa a posição de leitura.

O identificador do lançamento localiza o registro oficial. O **identificador do evento da outbox** permanece estável a cada tentativa de entrega. Saldo diário grava esse identificador junto com a atualização da projeção e, quando usa o feed, com o avanço do cursor.

O fechamento é a abertura mais os créditos, menos os débitos do dia. Ele serve de abertura para o dia seguinte (**RN4 e RN5**). A janela de registro aceita **D−1 e D**, pelo calendário de São Paulo (**DC2**). A recomposição começa na data de referência aceita do lançamento retroativo. A data em que o registro foi feito é usada para validar a janela no momento do registro. O histórico oficial é preservado durante a primeira versão, sem expurgo automático (**DC4**).

## Arquitetura de integrações

Se Lançamentos ou seu banco de dados ficar indisponível, param as novas gravações e a entrega de novos eventos a partir da outbox. O Saldo diário continua consultando a última projeção disponível. Na alternativa com RabbitMQ, mensagens já entregues à fila ainda podem ser aplicadas.

### Catálogo de APIs

As rotas abaixo compõem a proposta do contrato `v1`.

**Serviço de Lançamentos. Rotas para a operação do caixa**

```http
POST /api/v1/lancamentos
GET /api/v1/lancamentos
POST /api/v1/lancamentos/{id}/estornos
```

O registro retorna `201 Created` com o identificador do lançamento e a data de referência aceita. O estorno retorna `201 Created` com o identificador da movimentação criada. A listagem retorna `200 OK` e usa `inicio` e `fim`. Uma repetição com a mesma chave de idempotência e o mesmo conteúdo recupera o resultado original. A tentativa de criar um segundo estorno recebe `409 Conflict` (**RN2**). Uma data fora da janela aceita recebe `422 Unprocessable Content` (**DC2**).

**Serviço de Lançamentos. Rota pública de exportação**

GET /api/v1/lancamentos/exportacao.csv?inicio&fim

O arquivo usa ponto e vírgula como separador e codificação UTF-8.

**Serviço de Lançamentos. Rotas internas para Saldo diário**

```http
GET /api/interna/v1/lancamentos/feed
GET /api/interna/v1/lancamentos/recorte
```

O feed retorna `200 OK` com as movimentações posteriores à posição `apos`, em ordem crescente, até o máximo indicado em `limite`. Uma lista vazia indica que não há novas movimentações para aquela posição. A rota de recorte retorna `200 OK` com o ponto de corte e os lançamentos oficiais **do mesmo recorte consistente**. O Saldo diário usa a resposta para reconstrução após concluir a leitura.

**Serviço de Saldo diário. Rotas de consulta**

```http
GET /api/v1/saldos-diarios/{data}
GET /api/v1/saldos-diarios
```

As duas rotas retornam `200 OK` com abertura, créditos, débitos e fechamento. A segunda usa `inicio` e `fim` para consultar um intervalo (**RF8 e RF12**). O teste comparativo da ADR2 usa essa mesma consulta por intervalo nos dois canais.

### Governança de APIs

Cada serviço mantém e versiona o contrato das rotas que oferece. A especificação reúne parâmetros, campos e códigos de resposta. Se RabbitMQ for escolhido, o contrato da mensagem também será versionado. Mudanças devem atualizar a especificação, a implementação e os testes afetados. Alterações no formato da movimentação devem considerar os **eventos gravados na outbox que o Saldo diário ainda não processou**.

As permissões estão descritas em **Segurança no consumo**. As evidências ficam no **documento 04 (Resultados dos testes)**.

## Decisões arquiteturais

| Decisão | Critério | Status |
|---|---|---|
| **ADR1. Separação entre registro e saldo diário** | Manter a confirmação do registro disponível durante uma falha do Saldo diário. | **Definida** |
| **ADR2. Canal de entrega das movimentações** | Comparar o esforço de implementação e operação e o efeito das falhas persistentes sobre a atualização do saldo. | **Proposta** |
| **ADR3. Projeção de consulta e reconstrução** | Recompor o saldo a partir do histórico oficial e preservar uma projeção consistente para consulta. | **Proposta** |
| **ADR4. Entrada HTTPS na implantação de referência** | Restringir a exposição às APIs de negócio e encaminhar chamadas aos serviços pela rede privada. | **Proposta** |

### ADR1. Separação entre registro e saldo diário

| Alternativa | Trade-off para o Controle de Caixa |
|---|---|
| **Monólito modular** | Um processo simplifica implantação e operação. O registro e a consulta compartilham a mesma unidade de execução. Separar a execução do processamento do saldo seria necessário para demonstrar o isolamento de falhas entre processos. |
| **Microsserviços com dois serviços independentes** | É o desenho adotado. Lançamentos e Saldo diário podem ser interrompidos e atualizados separadamente. Em troca, a atualização assíncrona exige controlar pendências, reentregas e a defasagem do saldo. |
| **SOA com barramento corporativo** | Pode aproveitar uma infraestrutura de integração existente e compartilhar mediação e governança. O cenário descreve apenas dois serviços e um consumidor. Um barramento dedicado acrescentaria configuração e operação para um fluxo único. |

A confirmação ocorre após a gravação em Lançamentos, enquanto o Saldo diário incorpora a movimentação em seguida.

### ADR2. Canal de entrega das movimentações

A decisão compara o esforço de implementação e operação com base em quatro critérios medidos no teste local.

1. **Continuidade do registro.** Verificar se Lançamentos confirma novas movimentações enquanto a falha de processamento está ativa.
2. **Pendências e impacto no saldo.** Identificar quais movimentações ficam pendentes, quais são aplicadas e quais valores a consulta devolve durante a falha.
3. **Encaminhamento à fila e reenvio.** Na alternativa com RabbitMQ, verificar se o evento chega à **fila de mensagens com falha persistente (DLQ)** e registrar os passos usados pela equipe de operação para reenviá-lo.
4. **Tempo de recuperação.** Medir o intervalo entre a correção da causa da falha e a primeira resposta da consulta com os saldos recompostos. No RabbitMQ, esse intervalo inclui o reenvio manual.

| Alternativa | Avaliação |
|---|---|
| **Feed por cursor** | Recomendado para o MVP. Há um único consumidor, e a outbox já preserva o que precisa ser entregue. A aplicação assume a ordenação, a leitura e a retomada. |
| **RabbitMQ com fila quorum e DLQ** | Em avaliação. Um publicador entrega os eventos da outbox ao broker. A DLQ permite tratar uma pendência enquanto as demais mensagens seguem, na configuração avaliada. |
| **Kafka** | Descartado nesta versão. Há um único consumidor, a reconstrução parte dos lançamentos oficiais e a operação de um log de eventos dedicado acrescenta custo para o escopo atual. |

**Feed.** Um contador no banco de dados de Lançamentos atribui a posição na mesma transação que grava o lançamento e a outbox. A transação mantém a linha do contador bloqueada até confirmar ou desfazer a operação. Assim, uma posição posterior aguarda o desfecho da anterior. Uma sequência atribuída independentemente da confirmação poderia deixar uma movimentação invisível atrás de um cursor já avançado.

O atualizador permanece ativo no Saldo diário. Quando o feed estiver vazio, a espera antes da próxima leitura é de **1 segundo**, suposição adotada para o teste. Esse intervalo é avaliado no **QA4 (Atualização do saldo em operação normal)**. Em caso de falha persistente, o cursor fica antes do evento afetado. As posições seguintes aguardam e o saldo deixa de avançar. Se a rota interna ficar indisponível, a consulta continua usando a última projeção disponível.

**RabbitMQ.** O publicador marca o evento como publicado após confirmação do broker. O consumidor confirma o processamento após a gravação no banco de dados do Saldo diário. Após as tentativas previstas, uma mensagem com falha persistente pode seguir para a DLQ. A equipe de operação corrige a causa e reenvia a mensagem com o mesmo identificador. Outras mensagens podem ser aplicadas antes do reenvio, e a reaplicação recompõe o saldo a partir da data afetada. No MVP local, uma fila quorum com um único membro permite testar o fluxo de entrega e falha. A indisponibilidade desse único nó interrompe a mensageria.

A garantia de efeito único usa o **identificador do evento da outbox**, que permanece estável em todas as tentativas de entrega.

#### Teste comparativo dos canais

O teste usa a consulta por intervalo de **07/12/2026 a 08/12/2026**, com a data de negócio fixada em **08/12/2026**. A projeção inicial tem abertura e fechamento de R$ 0 nas duas datas, conforme a premissa de abertura inicial zero.

1. Pausar o atualizador do feed ou o publicador do RabbitMQ. Registrar R$ 100 com data de referência de 07/12. Verificar `201 Created` e a data retornada para evidenciar a aceitação do retroativo (**QA6 (Janela de retroatividade)**).
2. Usar o **identificador do lançamento retornado pela API** para localizar a linha da outbox. No ambiente de teste, configurar o Saldo diário para lançar uma exceção ao receber aquele **identificador do evento da outbox**, antes de alterar a projeção.
3. Registrar R$ 40 em 08/12 e verificar `201 Created`. Retomar a entrega com a falha ativa. No feed, observar o bloqueio do cursor. No RabbitMQ, observar o primeiro evento na DLQ e a aplicação do segundo.
4. Desativar a falha e marcar o início da medição. No RabbitMQ, incluir o reenvio manual da mensagem no tempo observado. Consultar o intervalo a cada segundo até receber os fechamentos esperados.

| Momento | Feed por cursor | RabbitMQ com DLQ |
|---|---|---|
| **Durante a falha** | 07/12 abre e fecha em R$ 0. 08/12 abre e fecha em R$ 0. | 07/12 abre e fecha em R$ 0. 08/12 abre em R$ 0 e fecha em R$ 40. |
| **Após a recuperação** | 07/12 abre em R$ 0 e fecha em R$ 100. 08/12 abre em R$ 100 e fecha em R$ 140. | 07/12 abre em R$ 0 e fecha em R$ 100. 08/12 abre em R$ 100 e fecha em R$ 140. |

O **documento 04 (Resultados dos testes)** registra os valores observados, os passos manuais e o tempo de recuperação. Os dois marcos usam o relógio do mesmo executor em UTC, com resolução de observação de cerca de um segundo devido ao intervalo entre consultas.

### ADR3. Projeção de consulta e reconstrução

O Saldo diário pausa a aplicação de novas movimentações e aguarda o término da atualização em andamento. Depois, obtém de Lançamentos os registros oficiais e o ponto de corte do **mesmo recorte consistente**. Se a leitura for paginada, todas as páginas usam o mesmo recorte.

A recomposição ocorre em uma projeção separada. Enquanto isso, a consulta usa a **última projeção consistente**, que pode ficar defasada. Na alternativa com feed, o Saldo diário ativa a projeção reconstruída e grava o cursor do ponto de corte na mesma transação. O consumo retoma pelas posições posteriores. Se o canal mudar para RabbitMQ, a estratégia de retomada após o corte deve considerar mensagens já incorporadas ao recorte e preservar o efeito único.

O prazo de **60 segundos por leitura** e o limite de **três tentativas por execução** são suposições adotadas para o teste. Se a leitura exceder o prazo ou for interrompida, a projeção incompleta é descartada e a próxima tentativa obtém um novo recorte. Ao esgotar as tentativas, a execução termina como **Falha** e a última projeção consistente permanece ativa. O **QA2 (Recuperação do saldo diário)** verifica a retomada, a reentrega e os cenários de reconstrução.

### Acionamento e registro da reconstrução

No MVP local, a **equipe de operação** usa o comando documentado no README. O comando registra a solicitação com a **conta operacional** usada. O serviço de Saldo diário executa a reconstrução. O banco de dados admite **uma reconstrução ativa por vez**, incluindo solicitações aguardando execução.

| Tabela | Registro |
|---|---|
| `execucoes_reconstrucao` | Identificador, estado, horário de solicitação, horário de encerramento e conta operacional. Os estados são **Solicitada**, **Em execução**, **Concluída** e **Falha**. |
| `tentativas_reconstrucao` | Identificador da execução, número da tentativa, início e fim da tentativa, início e fim da leitura e ponto de corte. Os resultados são **Concluída**, **Prazo de leitura excedido** e **Falha**. |

`leitura_iniciada_em` marca o início da obtenção do recorte. `leitura_encerrada_em` marca o recebimento da última página ou a interrupção da leitura. Esses campos medem a leitura. `iniciada_em` e `encerrada_em` medem a tentativa inteira. O ponto de corte é registrado quando o recorte é obtido. A consulta das tentativas está no README.

### ADR4. Entrada HTTPS na implantação de referência

A proposta usa um **balanceador de aplicação gerenciado** como ponto de entrada HTTPS voltado à internet para a operação do caixa. A configuração encaminha apenas as rotas de negócio a Lançamentos e Saldo diário pela rede privada e bloqueia `/api/interna`, `/actuator` e suas subrotas. A autenticação, a autorização e a limitação de taxa são aplicadas pelos serviços. A rede restringe o acesso às rotas de negócio ao balanceador e preserva caminhos privados para integração e gestão.

```mermaid
flowchart TB
    U["Operação do caixa"] -->|"HTTPS"| G["Balanceador de aplicação gerenciado"]
    G -->|"HTTPS e rotas de negócio"| L["Lançamentos"]
    G -->|"HTTPS e rotas de negócio"| S["Saldo diário"]
    S -->|"Rede privada e rotas internas"| L
```

Como alternativa, o acesso direto por HTTPS na rede privada exige menos componentes, mas deixa a exposição das rotas a cargo de cada serviço. O balanceador gerenciado centraliza o roteamento por caminho e a terminação TLS, com custo próprio de infraestrutura. O produto deve ser o equivalente do provedor da implantação e oferecer entrada HTTPS voltada à internet, encaminhamento pela rede privada, roteamento por caminho e verificações de saúde. A estimativa usa o **AWS Application Load Balancer (ALB)** como referência. No MVP local, o **proxy reverso (Nginx)** no Docker Compose simula a fronteira para verificar quais rotas ficam expostas.

## Trade-offs

| Escolha | Ganho | Custo ou limite | O que orienta a revisão |
|---|---|---|---|
| **Separar Lançamentos e Saldo diário (ADR1)** | Uma falha de Saldo diário pode ser isolada sem interromper a confirmação de novos lançamentos. | A atualização assíncrona admite defasagem e exige controle de pendências e reentregas. | Verificar a continuidade do registro no QA1 e a latência de atualização no QA4. |
| **Recomendar o feed por cursor para o MVP (ADR2)** | Aproveita a outbox e reduz a infraestrutura para um único consumidor. | A aplicação assume ordenação e retomada. Uma falha persistente impede o avanço das movimentações seguintes. | Comparar com RabbitMQ pelo impacto na consulta, pelo tempo de recuperação e pelo esforço de tratar e reenviar pendências. |
| **Consultar uma projeção e reconstruí-la separadamente (ADR3)** | A consulta permanece disponível com a última projeção consistente durante a reconstrução. | O saldo pode ficar defasado. A reconstrução exige um recorte consistente, espaço para a projeção em construção e retomada a partir do corte. | Verificar reentrega e reconstrução no QA2 e medir desempenho no pico no QA3. Avaliar cache quando a medição identificar gargalo no banco e repetição de consultas. |
| **Compartilhar a instância PostgreSQL na implantação de referência** | Bases lógicas e credenciais próprias com custo e operação de uma única instância. | A instância é um ponto comum de falha e de disputa por recursos. | Avaliar separação física se a disponibilidade ou a capacidade exigirem isolamento adicional. |
| **Propor um balanceador gerenciado para a entrada HTTPS (ADR4)** | Centraliza certificados e exposição das rotas de negócio. O Nginx permite verificar essa política no MVP local. | O balanceador acrescenta custo e configuração específica do provedor. A simulação local valida a política no Nginx. | Executar o QA8 no MVP local e repetir a verificação na implantação de referência. |
| **Instrumentar os serviços e usar um verificador HTTP no MVP** | Permite demonstrar a notificação de atraso com Actuator e Micrometer. | A solução local exige manter o verificador e o receptor de teste. Uma plataforma gerenciada pode exigir outro coletor, configuração dos alertas e custo de ingestão. | Usar o QA7 para verificar que a implantação preserva a regra de abertura e recuperação do episódio. |
| **Servir a tela local pelo Nginx** | A tela consulta Lançamentos e Saldo diário de forma independente e apresenta os lançamentos durante uma falha do saldo. | A interface coordena as chamadas e o tratamento da falha parcial. Uma evolução para BFF, um serviço dedicado à interface, substitui a leitura agregada em `carregarConferencia()`. O registro continua usando a API de Lançamentos. | Adotar o BFF quando uma regra de composição ou recuperação precisar ser centralizada no servidor, por exemplo, quando mais de uma interface combinar os mesmos dados e tratar a indisponibilidade do saldo da mesma forma. Repetir a verificação de falha parcial da tela descrita no 04. |

## Segurança no consumo

| Quem acessa | Permissão |
|---|---|
| **Operação do caixa** | Usar as rotas de negócio para as quais a pessoa que opera o caixa tem permissão. |
| **Serviço de Saldo diário** | Chamar as rotas internas de Lançamentos para obter o recorte e, se o feed for escolhido, buscar as movimentações. |
| **Equipe de operação** | Solicitar a reconstrução pelo comando e acompanhar sua execução. A consulta às tabelas operacionais usa uma credencial de somente leitura. |

As rotas verificam as permissões. Uma credencial ausente ou inválida recebe `401 Unauthorized`. Uma credencial válida sem permissão para a operação recebe `403 Forbidden`. A especificação da API `v1` reúne os demais códigos de resposta.

O MVP usa HTTP Basic com duas contas de aplicação exclusivas do ambiente local, e a credencial vai em cada chamada. A conta de operador pode registrar e consultar movimentações. A conta de consulta pode listá-las e consultar o saldo, com registro reservado à conta de operador. A pessoa que usa a tela informa a credencial da conta escolhida. A tela mantém a credencial apenas em memória e a envia nas chamadas às rotas de negócio. O Nginx encaminha as chamadas e os serviços validam a identidade e as permissões. A credencial trafega sem cifra no HTTP local, restrito à máquina de desenvolvimento e à rede interna do Docker Compose.

No **MVP local**, o tráfego HTTP fica sem TLS e limitado à máquina de desenvolvimento e à rede interna do Docker Compose. As portas de teste publicadas ficam restritas à interface local. Na **implantação de referência**, a operação do caixa usa a entrada HTTPS proposta na **ADR4 (Entrada HTTPS na implantação de referência)**. As conexões entre o balanceador e as APIs e entre os serviços usam TLS pela rede privada. O banco de dados e as interfaces de gestão ficam com acesso restrito na rede privada.

Cada serviço usa credenciais próprias para a sua base. Na implantação de referência, os volumes do PostgreSQL e as cópias de backup que contêm o histórico oficial devem ser criptografados em repouso. As rotas de saúde e métricas ficam em uma porta de gestão. A equipe de operação acessa essas interfaces, e o verificador acessa apenas o grupo de atualização do saldo. Se RabbitMQ for adotado, as permissões de publicação e consumo são atribuídas aos respectivos componentes. O reenvio da DLQ cabe à equipe de operação.

### Proteção das APIs e evidências

| Controle | Aplicação | Como verificar |
|---|---|---|
| **Autenticação e autorização** | Exigir credencial válida nas rotas de negócio. Reservar feed e recorte à identidade autorizada do Saldo diário. Restringir as interfaces de gestão à equipe de operação. | Confirmar `401` sem credencial válida. Com a conta de consulta local, confirmar `200` na listagem de lançamentos e `403` ao tentar registrar uma movimentação em `POST /api/v1/lancamentos`. Confirmar que a identidade autorizada do Saldo diário consegue acessar essa rota pela rede interna. |
| **Exposição de rotas** | O **proxy reverso (Nginx)** no Docker Compose publica as rotas de negócio e bloqueia `/api/interna` e `/actuator`. Na implantação de referência, o balanceador de aplicação gerenciado da ADR4 aplica a mesma política de exposição. | Executar a simulação e registrar a resposta a uma rota de negócio, a recusa das rotas internas no endereço publicado e o acesso direto ao feed ou recorte pela rede interna. O **QA8 (Exposição das rotas)** verifica esse comportamento. As verificações de identidade são feitas nos serviços reais. |
| **Criptografia** | Na implantação de referência, proteger o tráfego com TLS e usar criptografia em repouso nos volumes e backups do PostgreSQL. O MVP usa HTTP restrito à máquina de desenvolvimento. | Na implantação de referência, verificar a configuração TLS das interfaces e os controles de criptografia dos volumes e backups. |
| **Proteção contra entradas maliciosas** | Validar tipo, formato e tamanho dos dados na entrada. Usar consultas parametrizadas para dados fornecidos pelo cliente. | Registrar casos de entrada inválida rejeitada e conferir que a requisição rejeitada não criou nem alterou uma movimentação. |
| **Proteção contra consumo excessivo de recursos** | Limitar paginação, tamanho de requisição, intervalo consultado e concorrência. Na implantação de referência, aplicar também limite de taxa por cliente e operação. | Testar o limite e uma requisição acima dele. Registrar o valor configurado e a resposta obtida. Executar o QA3 com limites compatíveis com a carga de aceitação. |
| **Permissões sobre os dados** | Usar credenciais próprias por base. A credencial de acompanhamento da reconstrução recebe acesso somente de leitura às tabelas de execução e tentativas. | Registrar o papel conectado e testar a recusa de `INSERT`, `UPDATE` e `DELETE` nas duas tabelas. |
| **Conta de teste do controle do atualizador** | No perfil de teste, permitir consultar o controle e atualizar somente a coluna `pausado` do registro `saldo_diario`. | Registrar o papel conectado, confirmar a pausa e a retomada e verificar a recusa de alterar outras colunas, inserir ou remover registros e gravar em outras tabelas da base. |

O **documento 04 (Resultados dos testes)** registra o procedimento, a configuração e os resultados observados. O **QA5 (Isolamento entre estabelecimentos)** permanece condicionado à ampliação prevista no **RNF9**.

## Monitoramento e observabilidade

O **Spring Boot Actuator** expõe a saúde dos serviços. O **Micrometer** registra a taxa de sucesso e a latência da consulta, o tempo até a inclusão da movimentação no saldo, a idade da pendência mais antiga e as falhas de atualização. Os registros da reconstrução permitem distinguir a duração da leitura da duração da tentativa inteira.

Lançamentos e Saldo diário usam o **identificador do evento da outbox** para correlacionar os logs de confirmação e aplicação. Credenciais e valores financeiros ficam fora dos logs. Assim, é possível distinguir uma consulta indisponível de uma consulta que responde com saldo defasado (**RNF12**).

### Alertas operacionais

| Controle | Funcionamento no MVP local |
|---|---|
| **Idade da pendência mais antiga** | Com o feed por cursor, o indicador lê o último cursor aplicado no banco de dados de Saldo diário e consulta a API interna de Lançamentos com `apos` igual a esse cursor e `limite=1`. A idade é a diferença entre a hora atual e o instante do registro do primeiro item. Uma lista vazia indica ausência de pendências. Falha na leitura deixa a idade desconhecida. A medição funciona com o atualizador pausado. Se RabbitMQ for escolhido, a ADR2 deve definir a fonte da idade antes de executar o teste do alerta. |
| **Verificações de saúde** | O balanceador usa o grupo de consulta, com a disponibilidade da API de consulta e do banco de dados de Saldo diário. A verificação usada para reinício avalia apenas o processo. O verificador do alerta consulta `/actuator/health/atualizacao-saldo` na porta de gestão. O estado agregado de saúde fica fora das decisões de roteamento e reinício. |
| **Regra de disparo** | O verificador consulta o indicador a cada 10 segundos. Abre um episódio após sete leituras consecutivas com idade acima de 30 segundos e pelo menos 60 segundos entre a primeira e a última. Uma leitura sem pendência, com idade de até 30 segundos ou com idade desconhecida zera a sequência. A idade desconhecida interrompe a comprovação de atraso contínuo e é registrada como falha de medição. A indisponibilidade de Lançamentos é uma condição distinta. |
| **Avisos por episódio** | O verificador envia um aviso de abertura e um de recuperação, com o mesmo identificador de episódio. A primeira leitura válida sem pendência ou com idade de até 30 segundos encerra o episódio. Uma leitura desconhecida mantém o episódio aberto. O webhook identifica cada aviso pelo episódio e pelo tipo, preservando um único registro em caso de nova tentativa de entrega. |
| **Destino** | O verificador envia o aviso por HTTP ao webhook de teste `http://webhook-alertas:8080/alertas`, na rede privada do Docker Compose. O receptor registra o horário de recebimento em UTC para conferência pela equipe de operação. |

O **QA7 (Alerta de atualização atrasada)** verifica os avisos de abertura e recuperação. Os intervalos e limites são suposições adotadas para o teste. O **documento 04 (Resultados dos testes)** registra as respostas da API de consulta, as leituras do indicador e os horários de recebimento dos avisos.

### Evolução futura

A notificação automática para reconstruções encerradas como **Falha** pode ser acrescentada a partir do histórico de execuções. A equipe de operação já pode consultar o resultado nesse histórico e nos logs.

## Tecnologias do MVP local

| Tecnologia | Uso e justificativa |
|---|---|
| **Java 21 e Spring Boot** | Implementação dos serviços com uma stack familiar, com suporte às APIs HTTP e à coordenação das transações. |
| **Spring Security** | Autenticação e autorização nas operações de negócio e nas rotas internas e de gestão. |
| **PostgreSQL** | Duas bases lógicas, com credenciais próprias, na mesma instância local. Mantém os lançamentos, a outbox e a projeção com gravações transacionais e valores em centavos inteiros. |
| **Flyway** | Migrações versionadas para reproduzir o esquema em execução local e nos testes. |
| **Docker e Docker Compose** | Execução reproduzível dos serviços e do banco de dados em contêineres separados. |
| **Proxy reverso (Nginx)** | Simula a entrada no Compose e permite verificar o bloqueio de rotas internas e de gestão. |
| **JUnit e Testcontainers** | Testes de regras e de integração com PostgreSQL, incluindo as restrições, a retomada e o efeito único. |
| **k6** | Ferramenta proposta para o **QA3 (Consulta na demanda de pico)**. |
| **Spring Boot Actuator e Micrometer** | Saúde e métricas dos serviços. |
| **Verificador HTTP de alertas** | Consulta o grupo de atualização do saldo e aplica a regra de leituras consecutivas. |
| **Webhook HTTP de teste** | Registra o recebimento do aviso como evidência do teste. |
| **HTTP interno com feed por cursor** | Alternativa recomendada na ADR2. |
| **RabbitMQ com fila quorum e DLQ** | Alternativa em avaliação. Se escolhido, integra o Docker Compose. |

### Tecnologia da implantação de referência

| Tecnologia | Uso e justificativa |
|---|---|
| **Balanceador de aplicação gerenciado (AWS ALB como referência)** | Recebe HTTPS da operação do caixa pela internet, encaminha as rotas de negócio pela rede privada e verifica a saúde dos destinos. Corresponde à entrada da ADR4. |

## Cenários de implantação

A arquitetura define como a solução se divide em componentes e quais dependências cada um tem. A ADR1 registra essa escolha. A hospedagem define onde os componentes executam e orienta os cenários de implantação e os custos.

Além da hospedagem autogerenciada em VMs, uma plataforma de contêineres gerenciados pode executar as mesmas imagens e reduzir a manutenção do host, desde que ofereça acesso privado ao PostgreSQL e suporte à execução do atualizador. **Serverless** também pode hospedar os dois serviços. Nesse modelo, o atualizador do feed precisa permanecer ativo ou ter um gatilho compatível com a meta de propagação. Uma opção acionada por mensagens exige ainda um mecanismo para publicar os eventos da outbox. A estimativa de cada alternativa inclui a execução do atualizador e a persistência.

No **MVP local**, Lançamentos, Saldo diário e PostgreSQL rodam em contêineres separados na mesma máquina. O **QA1 (Serviço de saldo indisponível)** interrompe apenas o Saldo diário. Lançamentos e o banco de dados permanecem disponíveis durante o teste. Para validar o alerta de atraso, o Docker Compose inclui o verificador e o webhook de teste na rede privada, com a pausa do atualizador controlada em tempo de execução pela tabela de teste de Saldo diário. A consulta e o indicador permanecem ativos durante a pausa.

Na demonstração local, a data de negócio é a data corrente em `America/Sao_Paulo` no início do roteiro. A entrada de R$ 100 e o registro de R$ 40 durante a falha usam essa mesma data. Se houver virada do dia civil durante a execução, reiniciar o cenário com a nova data.

Na **implantação de referência**, os serviços continuam empacotados em contêineres. Para estimar a hospedagem dos serviços na rede privada, o cenário de referência considera uma VM para executar os contêineres de Lançamentos e Saldo diário e outra para hospedar o PostgreSQL com armazenamento persistente e as duas bases lógicas. As VMs são a infraestrutura de execução. A separação entre as máquinas reserva recursos para o banco de dados e permite operá-lo separadamente da aplicação. A entrada HTTPS das rotas de negócio pela internet fica no balanceador de aplicação gerenciado da **ADR4 (Entrada HTTPS na implantação de referência)**. Os dois serviços continuam compartilhando a VM da aplicação e a instância PostgreSQL.

### Custos de infraestrutura e licenças

A estimativa considera duas VMs Linux como referência de hospedagem, com **2 vCPUs e 4 GB de memória por VM** como suposição de dimensionamento. Nos planos por hora, são consideradas **730 horas mensais por VM**. A conversão usa a PTAX de venda de **08/12/2026**, de **R$ 5,7726 por US$ 1**, com arredondamento ao final. As fontes estão no README, na seção **Fontes da estimativa de infraestrutura**.

| Provedor | Configuração | Cálculo para duas VMs | Subtotal mensal | Verificação |
|---|---|---|---|---|
| **AWS** | Lightsail Linux de 4 GB, com IPv4 e SSD incluídos | 2 × US$ 24,00 | **US$ 48,00 (R$ 277,08)** | Tarifa de referência, a conferir na página oficial. |
| **Microsoft Azure** | Linux `Standard_B2s` em East US | 2 × 730 h × US$ 0,0416/h | **US$ 60,74 (R$ 350,60)** | Referência de dezembro de 2026, sem reconferência oficial da tarifa regional. |
| **Google Cloud** | Linux `e2-medium` em Northern Virginia | 2 × 730 h × US$ 0,0377/h | **US$ 55,04 (R$ 317,74)** | Referência de dezembro de 2026, sem reconferência oficial da tarifa regional. |

Os valores da tabela são subtotais das VMs.

| Componente adicional | Estimativa mensal |
|---|---|
| **AWS Application Load Balancer (ADR4)** | Referência para Norte da Virgínia. A parcela fixa é **US$ 0,0225/h × 730 h**. Com a suposição de **1 LCU média por hora**, a parcela de capacidade é **US$ 0,008 × 730 LCU-horas**. O componente soma **US$ 22,27/mês (R$ 128,53)**. O valor em reais usa o subtotal em dólares antes do arredondamento. A capacidade é uma referência de cálculo, e o consumo real depende do perfil de tráfego. |

Discos e IPs cobrados à parte, backups, tráfego excedente, tributos e esforço de operação completam o orçamento de implantação. A referência usa o feed por cursor e prevê **R$ 0 de licença do PostgreSQL**.

Se RabbitMQ for escolhido, a suposição inicial é hospedá-lo na **VM da aplicação**. O software é distribuído sob a **Mozilla Public License 2.0 (MPL 2.0)**, com R$ 0 de licença. O broker compartilha os recursos e o risco de interrupção dessa VM. O subtotal deve ser revisto se os testes indicarem redimensionamento ou necessidade de máquina dedicada.

### Arquitetura de transição

O cenário prevê a implantação de uma solução de Controle de Caixa sem indicar sistema legado ou histórico a migrar. A arquitetura de transição fica fora do escopo desta versão.

## Como a arquitetura atende aos requisitos

| Comportamento | Atendimento no desenho |
|---|---|
| **Registrar créditos e débitos, listar o histórico e confirmar a gravação** (**RF1 a RF3 e RNF4**). | API de Lançamentos e confirmação após a gravação durável. |
| **Preservar o original, rastrear a movimentação e aplicar o estorno na data correta** (**RN1 a RN3, RF4 e RNF11**). | Histórico oficial, vínculo ao lançamento original e restrição de estorno único. |
| **Refletir as movimentações e preservar o efeito único** (**RF5 e RNF6**). | Outbox, chave de idempotência no registro e identificador do evento processado no Saldo diário. |
| **Apurar fechamento e abertura e consultar por data ou intervalo** (**RN4, RN5, RF6 a RF8 e RF12**). | Projeção diária com abertura, créditos, débitos e fechamento. |
| **Aceitar retroativos na janela e recompor os saldos afetados** (**RF9 e DC2**). | Validação no registro e recálculo a partir da data de referência aceita do lançamento retroativo. Verificação no **QA6 (Janela de retroatividade)**. |
| **Recuperar e reconstruir o saldo a partir do histórico** (**RF10, DC1 e DC4**). | Histórico preservado, recorte consistente e troca da projeção. Verificação no **QA2 (Recuperação do saldo diário)**. |
| **Manter o registro durante uma falha do Saldo diário** (**RNF1**). | Confirmação no banco de dados de Lançamentos. Verificação no **QA1 (Serviço de saldo indisponível)**. |
| **Atender à demanda de pico e avaliar sucesso e latência** (**RNF2, RNF3, RNF7 e DC3**). | Consulta da projeção. O **QA3 (Consulta na demanda de pico)** verifica **no mínimo 95% de sucesso** e mede em separado a meta inicial de **p95 de até 300 ms**. |
| **Atualizar o saldo em operação normal** (**RNF5**). | Entrega e aplicação após a confirmação. O **QA4 (Atualização do saldo em operação normal)** mede a meta inicial de **p95 de até 5 segundos**. |
| **Ampliar a capacidade de consulta** (**RNF8**). | Dimensionar a API de consulta e as conexões ao banco conforme os testes. Em uma implantação com múltiplas instâncias, distribuir as requisições por um balanceador interno. |
| **Proteger o acesso e preservar a precisão dos valores** (**RF11, RNF9 e RNF10**). | Autenticação, autorização, criptografia em trânsito e em repouso na implantação, controles de entrada e consumo de recursos, credenciais próprias por base e armazenamento em centavos inteiros. |
| **Controlar a exposição das rotas** (**RNF9**). | A entrada HTTPS da **ADR4** encaminha as rotas de negócio e bloqueia as rotas internas e de gestão. O **QA8 (Exposição das rotas)** verifica a política pelo endereço exposto. |
| **Distribuir consultas entre réplicas** (**RNF8**). | O balanceador interno encaminha consultas às réplicas saudáveis do Saldo diário. O **QA3 (Consulta na demanda de pico)** mede a taxa de sucesso e a latência da configuração avaliada. |
| **Acompanhar falhas e tempos de processamento** (**RNF12**). | Métricas de operação e logs correlacionados pelo identificador do evento da outbox. |
| **Avisar quando a atualização do saldo estiver atrasada** (**RNF12**). | O **QA7 (Alerta de atualização atrasada)** verifica a continuidade da consulta e os avisos de abertura e recuperação do mesmo episódio. |
| **Restringir as rotas no endereço exposto ao caixa** (**RNF9**). | O **QA8 (Exposição das rotas)** verifica o acesso às rotas de negócio pelo ponto de entrada, o bloqueio das rotas internas e de gestão nesse endereço e o acesso autorizado pela rede interna. |
