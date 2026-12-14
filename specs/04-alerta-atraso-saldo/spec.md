# Especificação 04: alerta de atualização atrasada (QA7)

**Status:** revisada para o RabbitMQ, com a fonte da idade alinhada à arquitetura-alvo. Fonte da idade definida: outbox e `eventos_processados`, em leitura somente. Seguem abertas: onde o verificador roda e webhook de teste.
**Referências:** QA7 e RNF12 em `docs/01-negocio/03-requisitos.md`. QA7 em `docs/02-solucao/01-arquitetura-alvo.md`. Plano de verificação em `docs/05-operacao/05-plano-verificacao-alerta.md`. ADR2 (RabbitMQ no MVP1). Spec 05 (`criado_em` e `registradoEm`).

## Escopo

- Um **verificador**, processo separado, que lê a cada 10 segundos a outbox de Lançamentos e a tabela `eventos_processados` do Saldo diário, e registra a idade da pendência.
- Um **webhook de teste**, que grava os avisos de abertura e de recuperação do episódio.
- Uma **injeção de falha no leitor**, por comando, que faz o verificador tratar as leituras como desconhecidas. Nenhum serviço é alterado.

Fica fora deste incremento: o canal de avisos em produção, a integração com ferramentas de alerta, a medição contínua de todas as pendências (limite L1) e a medição de carga (QA3).

## Definições

- **Evento de teste:** movimentação registrada para o ensaio. O verificador conhece o seu ID.
- **Pendência:** evento de teste confirmado na outbox cujo ID ainda não aparece em `eventos_processados`. Inclui o evento ainda não publicado (`publicado_em` nulo) e o publicado que o consumidor não aplicou.
- **Idade da pendência:** diferença, em segundos, entre o instante da leitura e o `criado_em` da pendência mais antiga. Sem pendências, a idade é zero.
- **`criado_em`:** instante do registro. É o mesmo instante do `registrado_em` do lançamento, porque o `LancamentoService` usa a mesma variável para os dois.
- **Idade desconhecida:** a leitura não conseguiu consultar uma das duas bases.
- **Leitura acima do limite:** idade maior que 30 segundos.
- **Episódio:** sequência de leituras acima do limite, do aviso de abertura até o aviso de recuperação.

## Fonte e acesso

A fonte segue a arquitetura-alvo: a idade vem do evento confirmado mais antigo que ainda não aparece em `eventos_processados`, publicado ou não. Com o RabbitMQ parado, a pendência está na outbox, sem `publicado_em`. O cursor não é usado.

- **Lançamentos:** `SELECT id, criado_em FROM evento_outbox WHERE id = ANY(...)`, para os IDs de teste.
- **Saldo diário:** `SELECT evento_id FROM eventos_processados WHERE evento_id = ANY(...)`, para os mesmos IDs.
- O verificador usa um papel de banco **somente leitura**, criado para o ensaio. Ele não grava nada, e não passa por nenhuma rota de serviço.

Com o RabbitMQ parado, os eventos de teste ficam na outbox sem `publicado_em` e sem linha em `eventos_processados`, e a idade cresce. É o caso que o QA7 mede.

## Comportamentos e critérios de aceite

| ID | Comportamento | Critério de aceite | Teste previsto |
|---|---|---|---|
| A1 | Idade da pendência mais antiga | Com pendências, a idade é a diferença entre a leitura e o `criado_em` da mais antiga | `idadeEhDaPendenciaMaisAntiga` |
| A2 | Aplicação encerra a pendência | O ID presente em `eventos_processados` sai da conta de pendências | `eventoAplicadoSaiDaPendencia` |
| A3 | Sem pendência | Todos os IDs de teste aplicados: idade zero | `semPendenciaIdadeEZero` |
| A4 | Idade desconhecida | Falha de consulta em uma das bases: a leitura é desconhecida | `falhaDeLeituraMarcaIdadeDesconhecida` |
| A5 | Abertura após sete leituras | Sete leituras consecutivas acima de 30 segundos, com pelo menos 60 segundos entre a primeira e a última, geram um único aviso de abertura | `setePorcoesAcimaDoLimiteAbremEpisodio` |
| A6 | Sequência zerada | Leitura desconhecida, ou com idade de até 30 segundos, zera a contagem antes da abertura | `leituraAbaixoDoLimiteZeraASequencia` |
| A7 | Recuperação | A primeira leitura válida sem pendências ou com idade de até 30 segundos gera um único aviso de recuperação, com o mesmo identificador de episódio | `primeiraLeituraValidaGeraRecuperacao` |
| A8 | Desconhecida com episódio aberto | Leitura desconhecida mantém o episódio aberto, sem novo aviso | `desconhecidaMantemEpisodioAberto` |
| A9 | Falha antes da abertura | Falha injetada antes do aviso de abertura zera a sequência e não gera aviso | `falhaAntesDaAberturaZeraSequencia` |
| A10 | Falha depois da abertura | Falha injetada com o episódio aberto mantém o episódio, e não gera aviso de recuperação enquanto durar | `falhaDepoisDaAberturaNaoGeraRecuperacao` |
| A11 | Falha só no leitor | Lançamentos, o consumidor e a consulta mantêm os endereços e as respostas. A injeção não altera nenhum serviço | verificação manual no roteiro |

## Regras

- Os limites (30 segundos, sete leituras, 60 segundos e intervalo de 10 segundos) são suposições do teste, conforme o QA7.
- O webhook é de teste. Ele grava cada aviso com o horário de recebimento e não envia nada a terceiros.
- A consulta do movimento diário responde com a última projeção durante todo o ensaio.
- A ação do ensaio é a parada do RabbitMQ (`docker compose stop rabbitmq`). Nenhum serviço é pausado.

## Limites conhecidos

| # | Limite | Motivo | Gatilho para revisar |
|---|---|---|---|
| L1 | A medição cobre só os eventos de teste conhecidos | A arquitetura pede fechar a medição contínua por canal antes de habilitar o controle operacional. Fica aberta | Decisão sobre a medição de produção |
| L2 | Resolução de 10 segundos | Intervalo do verificador | Necessidade de medição mais fina |

## Decisões

1. **Onde o verificador roda.** Proposta: processo separado, em Java, no mesmo projeto. Alternativa: script PowerShell, mais simples, com menos controle da contagem. **A confirmar.**
2. **Fonte da idade.** Fechada: outbox e `eventos_processados`, em leitura somente, conforme a arquitetura-alvo.
3. **Falha injetada.** Fechada: comando que faz o leitor tratar as leituras como desconhecidas. Sem proxy e sem alteração de serviço.
4. **Webhook de teste.** Proposta: rota no próprio verificador, gravando os avisos em arquivo. Alternativa: processo separado. **A confirmar.**

## Histórico

- Rascunho inicial, com a fonte pelo cursor do feed de teste. Substituído pelo RabbitMQ.
- Revisão para o RabbitMQ: a idade vinha da fila, pela API de gestão. Substituída pela fonte da arquitetura-alvo, porque a API de gestão não enxerga mensagens já entregues e aguardando confirmação, e a leitura com `ack_requeue_true` altera a fila observada.
- Revisão atual: A9 dividido em falha antes e depois da abertura. A falha passa a ser injetada só no leitor.
