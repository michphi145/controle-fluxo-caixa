# 04. Requisitos e critérios de aceite

Este documento define o comportamento esperado do Controle de Caixa. A arquitetura que o atende está em [01. Arquitetura-alvo](../02-solucao/01-arquitetura-alvo.md). 
## Premissas usadas nesta especificação

A numeração segue a análise original. Esta seção reúne as premissas referenciadas nesta especificação.

| ID | Premissa |
|---|---|
| P3 | Em uma data sem movimentações, o movimento líquido diário é zero. |
| P5 | O indicador diário representa os créditos menos os débitos da própria data de referência. |
| P7 | Para avaliar o pico de 50 requisições por segundo, a análise considera que as requisições à Consolidação são consultas ao movimento líquido diário. |

## Regras de negócio

| ID | Regra |
|---|---|
| RN-01 | Um lançamento confirmado permanece no histórico com seus dados originais. |
| RN-02 | Cada lançamento pode receber um único estorno integral, vinculado ao lançamento original e de efeito financeiro oposto. |
| RN-03 | O estorno tem como data de referência o dia do registro. Seu efeito entra apenas na apuração dessa data. |
| RN-04 | O movimento líquido diário é a soma dos créditos menos os débitos da data de referência, incluídos os efeitos dos estornos. |
| RN-05 | Cada data é apurada independentemente, conforme P3 e P5. |

## Requisitos funcionais

| ID | Requisito | Origem |
|---|---|---|
| RF-01 | Registrar um crédito com valor, data e descrição. | Enunciado |
| RF-02 | Registrar um débito com valor, data e descrição. | Enunciado |
| RF-03 | Listar os lançamentos de um período para conferência. | Refinamento |
| RF-04 | Estornar integralmente um lançamento conforme RN-01 a RN-03. | Refinamento |
| RF-05 | Refletir cada lançamento confirmado e cada estorno no movimento líquido da respectiva data de referência. | Refinamento |
| RF-06 | Apurar créditos, débitos e movimento líquido por data de referência. | Enunciado e P5 |
| RF-07 | Exibir movimento líquido zero para datas sem movimentações. | P3 |
| RF-08 | Consultar o movimento líquido diário por data. | Enunciado |
| RF-09 | Aceitar lançamento retroativo na janela da DC2 e atualizar a apuração da data afetada. | Refinamento |
| RF-10 | Permitir que a equipe de operação solicite a reconstrução do movimento líquido a partir do histórico oficial. | Refinamento |
| RF-11 | Autenticar e autorizar o acesso às operações e aos dados do caixa. No MVP1, a API usa HTTP Basic com as contas de aplicação operador e consulta. No MVP2, a entrada valida o token do usuário e os componentes usam identidades técnicas distintas. | Refinamento de segurança |
| RF-12 | Consultar o movimento líquido diário por intervalo de datas. | Refinamento |
| RF-13 | Exportar o movimento líquido diário e os lançamentos detalhados em CSV para o período solicitado. | Definição da análise |

## Requisitos não funcionais

| ID | Requisito | Origem |
|---|---|---|
| RNF-01 | Manter o registro disponível durante a interrupção do Consolidação, enquanto Lançamentos e seu banco de dados estiverem disponíveis. | Enunciado |
| RNF-02 | Atender o pico de 50 consultas ao movimento líquido diário por segundo. | Enunciado e P7 |
| RNF-03 | No pico, retornar o movimento líquido esperado, dentro do tempo limite do QA3, em no mínimo 95% das consultas válidas. | Enunciado e DC3 |
| RNF-04 | Confirmar o lançamento somente após a gravação durável. Preservar lançamentos confirmados para aplicação ou reconstrução. | Refinamento |
| RNF-05 | Em operação normal, refletir o lançamento no movimento líquido com meta inicial de p95 de até 5 segundos, da confirmação à disponibilidade na consulta. | Meta inicial da análise |
| RNF-06 | O sistema deve registrar, para cada lançamento criado, a conta que o registrou e o horário do registro, sem expor credenciais. Trilha completa de alterações e exclusões fica fora do MVP. Repetir a solicitação com a mesma chave, o mesmo conteúdo e no mesmo estabelecimento preserva um único lançamento, e reentregar o evento com o mesmo identificador da outbox preserva um único efeito no movimento líquido. | Refinamento |
| RNF-07 | Medir a latência das consultas bem-sucedidas no pico, com meta inicial de p95 de até 300 ms. | Meta inicial da análise |
| RNF-08 | Permitir ampliar a capacidade de consulta de acordo com o gargalo medido, inclusive com réplicas da API quando aplicável. | Escalabilidade do enunciado |
| RNF-09 | Aplicar autenticação e autorização e restringir a exposição às rotas permitidas. No MVP local, a autenticação usa HTTP Basic sobre HTTP sem TLS, restrito à máquina de desenvolvimento. Na implantação de referência, proteger o tráfego com TLS e os dados sensíveis com criptografia em repouso. Manter segredos e valores financeiros fora dos logs. Se o escopo passar a atender mais de um estabelecimento, isolar os dados entre eles. | Segurança do enunciado e refinamento |
| RNF-10 | Representar valores monetários como inteiros em centavos para preservar a exatidão dos cálculos. | Refinamento |
| RNF-11 | Preservar a imutabilidade dos lançamentos e permitir rastreá-los até as solicitações que os originaram. | Refinamento |
| RNF-12 | Emitir métricas e logs estruturados com identificadores de correlação e avisar a equipe de operação sobre atraso persistente na atualização do movimento líquido. | Monitoramento e observabilidade do enunciado e refinamento |

## Decisões do case

| ID | Decisão | Status |
|---|---|---|
| DC1 | Após a recuperação, refletir no movimento líquido todos os lançamentos confirmados e preservar o valor diante de reentregas. | vigente |
| DC2 | Aceitar datas de ontem e de hoje, de D−1 a D, inclusive, pelo dia civil de São Paulo. Recusar datas anteriores e futuras. | vigente |
| DC3 | Tratar o pico de 50 requisições por segundo como consultas ao movimento líquido diário, conforme P7. Uma consulta é bem-sucedida quando retorna o movimento líquido esperado dentro do tempo limite definido no QA3. O aceite exige no mínimo 95% de consultas bem-sucedidas, equivalente ao limite de 5% de perda do enunciado. Avaliar separadamente a latência das consultas bem-sucedidas, com meta inicial de p95 de até 300 ms conforme RNF-07. | vigente |
| DC4 | Manter os lançamentos sem expurgo automático no MVP. O histórico oficial sustenta a reconstrução do movimento líquido. | vigente |

## Critérios de aceite

| ID | Cenário | Origem | Resultado esperado |
|---|---|---|---|
| QA1 | Consolidação indisponível | RNF-01 e RNF-04 | Com apenas Consolidação interrompido, a conta de operador registra uma movimentação válida. Lançamentos confirma a criação e a movimentação consta na listagem. Na demonstração da tela, a lista continua acessível e a indisponibilidade da consulta é informada. |
| QA2 | Recuperação do movimento líquido diário | DC1, DC4, RF-10 e RNF-06 | Após a retomada, o movimento líquido incorpora as movimentações confirmadas durante a interrupção. Reentregar um evento já aplicado com o mesmo identificador da outbox preserva o movimento líquido. A equipe de operação pode solicitar reconstrução sob demanda, e a consulta mantém a última projeção consistente até a troca. Ao exceder 60 segundos de leitura, o serviço descarta a projeção incompleta e inicia outra tentativa com novo recorte. Se uma tentativa posterior conclui a leitura em até 60 segundos, a nova projeção é ativada apenas após a reconstrução. Após três tentativas sem sucesso, a execução termina como **Falha** e a projeção anterior permanece ativa. O prazo e o limite de tentativas são suposições adotadas para o teste. |
| QA3 | Consulta na demanda de pico | RNF-02, RNF-03, RNF-07 e DC3 | Enviar 50 consultas válidas por segundo durante 300 segundos, totalizando 15.000. Pelo menos 14.250 devem retornar o valor correto em até 2 segundos. Erros, resultados incorretos e respostas fora do prazo contam como falhas. Medir separadamente o p95 das respostas bem-sucedidas, com meta inicial de até 300 ms. A duração e o prazo são parâmetros adotados para o teste. |
| QA4 | Atualização do movimento líquido em operação normal | RNF-05 | Medir o tempo entre a confirmação do lançamento e a primeira consulta que reflete seu efeito. Avaliar a meta inicial de p95 de até 5 segundos. |
| QA5 | Isolamento entre estabelecimentos | RF-11 e RNF-09 | Se houver ampliação para mais de um estabelecimento, uma identidade autorizada acessa os dados do estabelecimento ao qual pertence e tem acesso recusado aos dados de outro. |
| QA6 | Janela de retroatividade | RF-09 e DC2 | Aceitar um lançamento com data de ontem e confirmar sua data na resposta. Após a aplicação, conferir a alteração do movimento líquido de ontem e a preservação do valor de hoje. Recusar lançamentos com data anterior a ontem ou futura. |
| QA7 | Alerta de atualização atrasada | RNF-12 | Com o broker parado e uma movimentação confirmada, a consulta responde com a última projeção consistente. O alerta de atraso avisa a operação quando a pendência mais antiga ultrapassa 300 segundos por 10 minutos. Após a retomada, o alerta se resolve no mesmo intervalo de verificação. Os limites seguem o plano de transição (MVP2). |
| QA8 | Exposição das rotas | RNF-09 | Uma consulta de negócio válida e autorizada retorna `200 OK` pelo endereço exposto ao caixa. As rotas sob `/api/interna` e `/actuator` são recusadas nesse endereço. |
| QA9 | Consistência do CSV | RF-13, RF-03 e RN-04 | Exportar um período com créditos e débitos. As linhas de detalhe e os totais por data devem vir do mesmo recorte do histórico oficial. A coluna `tipo_registro` distingue `consolidado` de `detalhe`. |

No QA3, a carga é preparada com credenciais e parâmetros válidos, datas presentes na base de teste e resultados esperados conhecidos. A validade é conferida antes do envio. Se o serviço rejeitar uma dessas consultas, devolver movimento líquido diferente do esperado, exceder o prazo ou deixar de responder, a consulta permanece no denominador e conta como falha.

No QA8, a simulação local com Nginx e a implantação de referência têm evidências próprias. Os resultados são registrados no 04 à medida que cada ambiente é testado.

## Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 14/12/2026 | Arquivo renomeado de 03-requisitos.md para 04-requisitos.md. IDs no formato da nomenclatura: RF-01 a RF-13, RNF-01 a RNF-12 e RN-01 a RN-05. Referências internas atualizadas. | Arquitetura |
| 14/12/2026 | QA7 reescrito sem webhook, com o alerta de atraso do MVP2 (300 segundos por 10 minutos). Status das decisões de contexto (DC1 a DC4) trocado para vigente, conforme a nomenclatura. | Arquitetura |
| 14/12/2026 | QA8 ajustado ao critério revisado: removido o trecho sobre o acesso interno da Consolidação, porque o feed por cursor não foi adotado e a rota não existe no código. | Arquitetura |
| 14/12/2026 | RNF-06 reescrito para o que o sistema registra hoje: conta e horário do registro, com a trilha completa fora do MVP. A idempotência e a reentrega continuam no mesmo requisito. | Arquitetura |
