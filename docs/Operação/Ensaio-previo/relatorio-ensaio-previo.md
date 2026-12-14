# Relatório do ensaio prévio — Controle de Caixa

Data da rodada: 13/12/2026, das 17:03 às 20:38 (horário de Brasília).
Ambiente: Windows PowerShell 5.1, Docker Desktop, Java 21, Spring Boot 3.3.5, PostgreSQL 16, RabbitMQ 3.13, k6 v2.4.0.
Pasta: `docs\Operação\Ensaio-previo`. A rodada oficial será em `docs\Operação\Evidencias-2026-12-13`, ainda não iniciada.

## Testes automatizados

- Saldo: 17 testes, 0 falhas, `BUILD SUCCESS`, código de saída 0.
- Lançamentos: 22 testes (14 de lançamentos e 8 de publicação), 0 falhas, `BUILD SUCCESS`, código de saída 0.
- Houve uma execução incompleta da suíte do Saldo (código -1), refeita isoladamente e depois em suíte completa. O arquivo incompleto é um rascunho.

## Migrações

- Base limpa: V1 a V5 aplicadas com sucesso, e a tabela `evento_outbox` criada com o índice de pendentes.
- Base com dados (V4 com dados, depois V5): o evento existente foi mantido, com `publicado_em` vazio e `tentativas` = 0.

## Cenas

| Cena | Resultado | Observação |
|---|---|---|
| Aceite da primeira fatia | Líquido 6000 centavos, outbox publicada, fila consumida | Linha 3089 da transcrição tem um falso "OK", que não é evidência. |
| F1 — queda do RabbitMQ | Evento pendente com broker parado; publicado depois do retorno | `publicado_em` registrado; `ultimo_erro` mantém o último erro. |
| F2 — queda do consumidor | Mensagem aguardando; aplicada uma vez depois da retomada | Líquido 8500 após retomada. |
| F3 — reentrega | Reenvio roteado; saldo sem alteração (6000) | Limitação: sem log de consumo do momento do reenvio; captura de fila do momento não feita. |
| F4 — falha persistente e DLQ | Mensagem na DLQ; reenvio após correção | Líquido 8500 durante a falha; 7500 depois do reenvio. Log confirma a falha do evento db4dd110. |
| QA3 — consulta no pico (preliminar) | 14967 de 15001 sem falha (99,77%); p95 de 111,68 ms | 34 timeouts de 2 s (0,23%), causa não confirmada; medição oficial no MVP2. |

## Limitações

1. F3: a prova de entrega única depende da fila vazia e do saldo sem alteração, não de log de consumo do momento.
2. QA3: 34 timeouts concentrados em um segundo, com causa não confirmada, em máquina local.
3. Plugin `rabbitmq_management` habilitado manualmente, perdido se o container for recriado.
4. A linha "OK" falsa do aceite (transcrição, linha 3089) foi desconsiderada.
5. Esta rodada é ensaio local. A evidência oficial será em `Evidencias-2026-12-13`.

## Próximos passos

- Investigar a causa dos timeouts do QA3 antes da rodada oficial.
- Capturar fila e log no mesmo instante do reenvio na F3 da rodada oficial.
- Incluir o plugin de gerenciamento na imagem ou documentar sua habilitação no procedimento.

## Relação entre o ensaio e a rodada oficial

- Esta rodada é um ensaio. Todos os números aqui são referência de teste e não são resultado oficial.
- Cada critério terá uma versão oficial, executada a partir do zero, com o roteiro corrigido, em `Evidencias-2026-12-13`.
- Os números do ensaio não entram no relatório final como resultado oficial.
- Os testes feitos depois da rodada (spike do QA9 e teste de concorrência) também são ensaio e devem ser registrados como tal.

## Spike de viabilidade do QA9 e teste de concorrência (ensaio)

- **Viabilidade:** a comparação por data, feita só com as APIs existentes (Lançamentos e Saldo), bate nos dias sem escrita e no dia com 60 lançamentos de R$ 1,00, depois que os eventos foram publicados e consumidos (spike-pos-publicador.txt: 13500 nos dois lados, `Dias divergentes: 0 de 2`).
- **Divergência observada:** com o publicador parado, 60 eventos ficaram pendentes na outbox (60 de 64), a fila principal ficou vazia e o Saldo não aplicou nenhum deles. O 13/12 divergiu nas cinco execuções do teste de concorrência (`Dias divergentes: 1 de 2`).
- **Causa:** o publicador não estava rodando depois da subida das APIs. Depois de iniciá-lo com o perfil `publicador`, a outbox zerou e a comparação passou.
- **Limitação para o QA9:** o spike compara duas leituras feitas em momentos diferentes, Lançamentos e Saldo. Ele não prova que as duas são do mesmo instante. A consistência interna do CSV é verificada pela própria exportação, que gera totais e detalhes de uma única consulta.
- **Correção de leitura:** uma fila vazia com um consumidor não prova que o Saldo processou tudo, porque nada pode ter chegado à fila. Esse erro foi identificado e corrigido nesta rodada.

## QA6 — Janela de retroatividade (ensaio)

- Registro com data de ontem aceito (`201`); líquido de ontem subiu de 0 para 10000 centavos; líquido de hoje permaneceu em 13500.
- Registros com anteontem e amanhã recusados (`422`).
- Os dados desse teste entram no ensaio (o dia 12/12 do ensaio recebeu 10000 centavos), não no resultado oficial.

## QA1 — Consolidação indisponível (ensaio)

- Com o Saldo parado, o registro de R$ 50,00 foi aceito (`201`), apareceu na listagem de Lançamentos e ficou na fila com 0 consumidores.
- Depois da retomada, o líquido de 13/12 subiu de 13500 para 18500 centavos e a fila voltou a 0 mensagens.
- Os dados são de ensaio. O nome do QA1 precisa ser confirmado entre o registro e o documento de requisitos antes da oficial.

## QA4 — Atualização em operação normal (ensaio)

- 30 de 30 amostras com efeito observado no Saldo.
- p95 de 992 ms, contra a meta de 5000 ms; mínimo de 475 ms e máximo de 996 ms.
- Limitações: amostras em sequência, sem carga concorrente, em uma máquina, com 30 amostras. A oficial deve usar amostra maior e registrar as condições.

## QA8 — Exposição das rotas (ensaio, critério revisado)

- Pela borda Nginx, as rotas de negócio respondem `200` com credencial, e `/api/interna` e `/actuator` respondem `403`, com ou sem credencial.
- Critério revisado em 13/12/2026: a parte de acesso interno da identidade da Consolidação ao feed e ao recorte saiu do critério, porque o canal escolhido é RabbitMQ.

## QA7 — Alerta de atualização atrasada (aguardando implementação e execução)

- Não há resultado de ensaio para este critério.
- O verificador, a regra de abertura e recuperação do episódio e o webhook de teste ainda não estão implementados. O Docker Compose ainda não os inclui.
- O plano de verificação (`plano-verificacao-alerta-de-saldo.md`) não está no projeto. A fonte da idade da pendência precisa ser confirmada antes da execução.
- O critério permanece no escopo de aceite do MVP local (RNF12). Sem a execução, o MVP local não pode ser apresentado como integralmente aceito. F1 e F2 demonstram continuidade e retomada, e o alerta é registrado separadamente.

## Decisão de canal e escopo do QA8

- A escolha do canal é RabbitMQ (decisão de 13/12/2026). O feed por cursor foi analisado como alternativa e não foi adotado.
- Por isso, essa parte não consta mais no critério do QA8.
- No MVP1, o QA8 é avaliado pela parte pública: rotas de negócio autorizadas com `200` e `/api/interna` e `/actuator` com `403`.
