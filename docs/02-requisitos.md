# 02. Requisitos e critérios de aceite

Este documento define o comportamento esperado do Controle de Caixa. A arquitetura que o atende está no **03 (Arquitetura-alvo)**. As evidências observadas são registradas no **04 (Resultados dos testes)**.

## Premissas usadas nesta especificação

A numeração segue a análise original. Esta seção reúne as premissas referenciadas nesta especificação.

| ID | Premissa |
|---|---|
| P3 | O saldo de abertura do primeiro dia é zero. |
| P5 | O saldo diário consolidado representa o fechamento do caixa, calculado a partir da abertura e dos efeitos das movimentações do dia. |
| P7 | Para avaliar o pico de 50 requisições por segundo, a análise considera que as requisições ao consolidado são consultas ao saldo diário. |

## Regras de negócio

| ID | Regra |
|---|---|
| RN1 | Um lançamento confirmado permanece no histórico com seus dados originais. |
| RN2 | Cada lançamento pode receber um único estorno integral, vinculado ao lançamento original e de efeito financeiro oposto. |
| RN3 | O estorno afeta a data em que é registrado. Se o original tiver outra data, o fechamento daquela data é preservado. Se ambos tiverem a mesma data, o fechamento considera os dois movimentos. A apuração é refeita da data do estorno em diante. |
| RN4 | O fechamento diário é a abertura mais os créditos menos os débitos, considerados os efeitos dos estornos (P5). |
| RN5 | A abertura de cada dia é o fechamento do dia anterior. A primeira abertura é zero, conforme P3 e a interpretação de saldo diário da P5. |

## Requisitos funcionais

| ID | Requisito | Origem |
|---|---|---|
| RF1 | Registrar um crédito com valor, data e descrição. | Enunciado |
| RF2 | Registrar um débito com valor, data e descrição. | Enunciado |
| RF3 | Listar os lançamentos de um período para conferência. | Refinamento |
| RF4 | Estornar integralmente um lançamento conforme RN1 a RN3. | Refinamento |
| RF5 | Refletir cada lançamento confirmado e cada estorno no saldo a partir da data da movimentação. | Refinamento |
| RF6 | Apurar abertura, total de créditos, total de débitos e fechamento por data. | Enunciado e P5 |
| RF7 | Transportar o fechamento de um dia para a abertura do seguinte. | P5 |
| RF8 | Consultar o saldo diário por data. | Enunciado |
| RF9 | Aceitar lançamento retroativo na janela da DC2 e recalcular os saldos a partir da data afetada. | Refinamento |
| RF10 | Permitir que a equipe de operação solicite a reconstrução do saldo a partir do histórico oficial. | Refinamento |
| RF11 | Autenticar e autorizar o acesso às operações e aos dados do caixa. No MVP local, a autenticação usa HTTP Basic com as duas contas de aplicação, operador e consulta. | Refinamento de segurança |
| RF12 | Consultar o saldo diário por intervalo de datas. | Refinamento |

## Requisitos não funcionais

| ID | Requisito | Origem |
|---|---|---|
| RNF1 | Manter o registro disponível durante a interrupção do Saldo diário, enquanto Lançamentos e seu banco de dados estiverem disponíveis. | Enunciado |
| RNF2 | Atender o pico de 50 consultas ao saldo por segundo. | Enunciado e P7 |
| RNF3 | No pico, retornar o saldo esperado, dentro do tempo limite do QA3, em no mínimo 95% das consultas válidas. | Enunciado e DC3 |
| RNF4 | Confirmar o lançamento somente após a gravação durável. Preservar lançamentos confirmados para aplicação ou reconstrução. | Refinamento |
| RNF5 | Em operação normal, refletir o lançamento no saldo com meta inicial de p95 de até 5 segundos, da confirmação à disponibilidade na consulta. | Meta inicial da análise |
| RNF6 | Repetir a solicitação com a mesma chave preserva um único lançamento. Reentregar o evento com o mesmo identificador da outbox preserva um único efeito no saldo. | Refinamento |
| RNF7 | Medir a latência das consultas bem-sucedidas no pico, com meta inicial de p95 de até 300 ms. | Meta inicial da análise |
| RNF8 | Permitir ampliar a capacidade de consulta de acordo com o gargalo medido, inclusive com réplicas da API quando aplicável. | Escalabilidade do enunciado |
| RNF9 | Aplicar autenticação e autorização e restringir a exposição às rotas permitidas. No MVP local, a autenticação usa HTTP Basic sobre HTTP sem TLS, restrito à máquina de desenvolvimento. Na implantação de referência, proteger o tráfego com TLS e os dados sensíveis com criptografia em repouso. Manter segredos e valores financeiros fora dos logs. Se o escopo passar a atender mais de um estabelecimento, isolar os dados entre eles. | Segurança do enunciado e refinamento |
| RNF10 | Representar valores monetários como inteiros em centavos para preservar a exatidão dos cálculos. | Refinamento |
| RNF11 | Preservar a imutabilidade dos lançamentos e permitir rastreá-los até as solicitações que os originaram. | Refinamento |
| RNF12 | Emitir métricas e logs estruturados com identificadores de correlação e avisar a equipe de operação sobre atraso persistente na atualização do saldo. | Monitoramento e observabilidade do enunciado e refinamento |

## Decisões do case

| ID | Decisão | Status |
|---|---|---|
| DC1 | Após a recuperação, refletir no saldo todos os lançamentos confirmados e preservar o valor diante de reentregas. | Definida |
| DC2 | Aceitar datas de ontem e de hoje, de D−1 a D, inclusive, pelo dia civil de São Paulo. A janela cobre ajustes do fechamento anterior e limita o período de recomposição no MVP. Recusar datas anteriores e futuras. | Definida |
| DC3 | Tratar o pico de 50 requisições por segundo como consultas ao saldo, conforme P7. Uma consulta é bem-sucedida quando retorna o saldo esperado dentro do tempo limite definido no QA3. O aceite exige no mínimo 95% de consultas bem-sucedidas, equivalente ao limite de 5% de perda do enunciado. Avaliar separadamente a latência das consultas bem-sucedidas, com meta inicial de p95 de até 300 ms conforme RNF7. | Definida |
| DC4 | Manter os lançamentos sem expurgo automático no MVP. O histórico oficial sustenta a reconstrução do saldo. | Definida |

## Critérios de aceite

| ID | Cenário | Origem | Resultado esperado |
|---|---|---|---|
| QA1 | Serviço de saldo indisponível | RNF1 e RNF4 | Com apenas Saldo diário interrompido, a conta de operador registra uma movimentação válida. Lançamentos confirma a criação e a movimentação consta na listagem. Na demonstração da tela, a lista continua acessível e a indisponibilidade do saldo é informada. |
| QA2 | Recuperação do saldo diário | DC1, DC4, RF10 e RNF6 | Após a retomada, o saldo incorpora as movimentações confirmadas durante a interrupção. Reentregar um evento já aplicado com o mesmo identificador da outbox preserva o fechamento. A equipe de operação pode solicitar reconstrução sob demanda, e a consulta mantém a última projeção consistente até a troca. Ao exceder 60 segundos de leitura, o serviço descarta a projeção incompleta e inicia outra tentativa com novo recorte. Se uma tentativa posterior conclui a leitura em até 60 segundos, a nova projeção é ativada apenas após a reconstrução. Após três tentativas sem sucesso, a execução termina como **Falha** e a projeção anterior permanece ativa. O prazo e o limite de tentativas são suposições adotadas para o teste. |
| QA3 | Consulta na demanda de pico | RNF2, RNF3, RNF7 e DC3 | Enviar 50 consultas por segundo durante 300 segundos, totalizando 15.000 consultas válidas. O prazo por consulta é de 1 segundo. No mínimo 95% de todas as consultas válidas enviadas retornam o saldo esperado dentro desse prazo. Avaliar em separado o p95 de latência das consultas bem-sucedidas, com meta inicial de até 300 ms. A duração e o prazo são suposições adotadas para o teste. |
| QA4 | Atualização do saldo em operação normal | RNF5 | Medir o tempo entre a confirmação do lançamento e a primeira consulta que reflete seu efeito. Avaliar a meta inicial de p95 de até 5 segundos. |
| QA5 | Isolamento entre estabelecimentos | RF11 e RNF9 | Se houver ampliação para mais de um estabelecimento, uma identidade autorizada acessa os dados do estabelecimento ao qual pertence e tem acesso recusado aos dados de outro. |
| QA6 | Janela de retroatividade | RF9 e DC2 | Aceitar um lançamento com data de ontem e confirmar sua data na resposta. Após a aplicação, o lançamento altera o fechamento de ontem e a abertura de hoje. Recusar lançamentos com data anterior a ontem ou futura. |
| QA7 | Alerta de atualização atrasada | RNF12 | Com o atualizador pausado e uma movimentação confirmada, a consulta responde com a última projeção consistente. O webhook registra um único aviso de abertura após sete leituras consecutivas acima de 30 segundos, com pelo menos 60 segundos entre a primeira e a última. Uma leitura com idade desconhecida zera a sequência e mantém aberto um episódio existente. A primeira leitura válida sem pendências ou com idade de até 30 segundos gera um único aviso de recuperação com o mesmo identificador de episódio. Os limites e a frequência são suposições adotadas para o teste. |
| QA8 | Exposição das rotas | RNF9 | Uma consulta de negócio válida e autorizada retorna `200 OK` pelo endereço exposto ao caixa. As rotas sob `/api/interna` e `/actuator` são recusadas nesse endereço. Pela rede interna, a identidade autorizada de Saldo diário consegue chamar a API interna de Lançamentos. |

No QA3, a carga é preparada com credenciais e parâmetros válidos, datas presentes na base de teste e resultados esperados conhecidos. A validade é conferida antes do envio. Se o serviço rejeitar uma dessas consultas, devolver saldo diferente do esperado, exceder o prazo ou deixar de responder, a consulta permanece no denominador e conta como falha.

No QA8, a simulação local com Nginx e a implantação de referência têm evidências próprias. Os resultados são registrados no 04 à medida que cada ambiente é testado.
