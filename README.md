# Controle de Caixa

Case técnico de controle de caixa de um comerciante. O sistema registra créditos e débitos, lista os lançamentos de um período, estorna lançamentos, apura o movimento líquido diário e exporta o período em CSV. O movimento líquido diário é a soma dos créditos menos os débitos da data de referência.

## Sobre esta versão

O contexto do case pedia uma solução simples, mas bem fundamentada. Por isso, esta versão implementa o MVP1 local, com dois serviços, duas instâncias de PostgreSQL e uma fila durável em um único nó. A replicação da fila e a implantação em nuvem ficam para o MVP2, descrito no plano de transição. A plataforma de nuvem escolhida é o Google Cloud.

As escolhas que mais pesam são estas:

* Cada dia é apurado por conta própria. O movimento líquido é o total de entradas menos o total de saídas daquela data, sem incluir o saldo de abertura.
* O lançamento só é confirmado depois de ser salvo. Se o sistema que atualiza a consulta estiver indisponível, o lançamento confirmado fica guardado e será considerado quando a atualização for retomada.
* O histórico de lançamentos é preservado. Como os registros não são apagados automaticamente, é possível recalcular o movimento líquido de uma data a partir do histórico oficial.

## Documentação

A arquitetura, decisões e os requisitos estão na pasta `docs/`:

* `docs/01-negocio/`: contexto, capacidades e domínios.
* `docs/02-solucao/`: arquitetura-alvo, plano de transição e arquitetura de dados.
* `docs/03-decisoes/adr/`: decisões de arquitetura (ADR).
* `docs/05-operacao/`: evidências e resultados dos testes.

## Componentes

| Componente | Responsabilidade | Porta local |
|---|---|---|
| Lançamentos | Registra, lista, estorna e exporta lançamentos. Grava o lançamento e o evento na mesma transação. | 8080 |
| Publicador | Mesmo JAR de Lançamentos, com o perfil `publicador`. Envia os eventos da outbox para o RabbitMQ. | sem HTTP |
| Consolidação (Saldo diário) | Consome os eventos e mantém o movimento líquido diário. Expõe somente consulta. | 8082 |
| RabbitMQ | Transporta os eventos entre os serviços. | 5672 (gestão: 15672) |
| Nginx | Expõe as rotas de negócio ao caixa e bloqueia as rotas internas. | 8081 |

Cada serviço tem o próprio banco PostgreSQL. No MVP1, são duas instâncias locais: Lançamentos na porta 5432 e Saldo na porta 5433.

## Pré-requisitos

* Java 21
* Maven 3.9 ou superior
* Docker Desktop

## Como executar (MVP1, local)

O arquivo `docker-compose.yml` que sobe os serviços e os bancos fica em `[caminho do yaml]`. Execute os comandos a partir da pasta onde ele está.

O Docker Compose sobe todos os componentes do MVP1 (os dois bancos PostgreSQL, o RabbitMQ e o Nginx) com um único comando e sempre com a mesma configuração. Assim, qualquer pessoa consegue repetir a demonstração local.

### 1. Subir a infraestrutura

```bash
docker compose up -d
```

Espere os bancos e o RabbitMQ ficarem saudáveis antes de seguir. Use `docker compose ps` para verificar.

### 2. Definir os segredos

Antes de subir os serviços, defina as senhas das contas de aplicação como variáveis de ambiente, sem gravá-las em arquivos:

* `OPERADOR_SENHA`: conta que registra lançamentos.
* `CONSULTA_SENHA`: conta que lê dados e exporta o CSV.

Os segredos são carregados pelo script `scripts/definir-segredos.ps1`. Os processos herdam as variáveis do terminal, então use a mesma janela do PowerShell para os passos seguintes.

### 3. Habilitar o plugin de gestão do RabbitMQ

```bash
docker compose exec rabbitmq rabbitmq-plugins enable rabbitmq_management
```

Esse plugin se perde quando o container é recriado. Nesse caso, repita o comando.

### 4. Subir o publicador e o Saldo diário

Lançamentos atende as requisições HTTP. O publicador e o Saldo são processos separados, e os dois precisam estar no ar para que o movimento líquido seja atualizado. No PowerShell:

```powershell
$publicador = Start-Process java -ArgumentList "-jar","servicos\lancamentos\target\lancamentos-0.1.0.jar","--spring.profiles.active=publicador" -PassThru
$saldo = Start-Process java -ArgumentList "-jar","servicos\saldo-diario\target\saldo-diario-0.1.0.jar" -PassThru
"Publicador: $($publicador.Id)  Saldo: $($saldo.Id)"
```

Guarde os dois PIDs. Eles são necessários para parar os processos depois.

### 5. Confirmar que a propagação funcionou

Antes de consultar o Saldo, confirme que o publicador esvaziou a outbox. O resultado esperado é `0`:

```bash
docker compose exec postgres-lancamentos psql -U lancamentos -d lancamentos -c "SELECT count(*) AS pendentes FROM evento_outbox WHERE publicado_em IS NULL;"
```

Para conferir a fila:

```bash
docker compose exec rabbitmq rabbitmqctl list_queues name messages consumers
```

A fila `consolidacao.movimentacoes` deve ter `0` mensagens e `1` consumidor. Uma fila vazia só mostra que nada está pendente na fila. Ela não prova que o Saldo aplicou tudo. Para isso, a referência é a verificação da outbox.

### 6. Parar os processos

Pare somente os processos que você iniciou, usando os PIDs guardados no passo 4:

```powershell
Stop-Process -Id $publicador.Id,$saldo.Id
```

## Contas locais

| Conta | Permissões |
|---|---|
| `operador` | Registra e lista lançamentos. |
| `consulta` | Lista lançamentos e exporta o CSV. O registro retorna `403`. |

As senhas vêm das variáveis `OPERADOR_SENHA` e `CONSULTA_SENHA`. O HTTP sem TLS vale só para este ambiente local (RF-11 e RNF-09).

## Exemplos de uso

Registrar um crédito. O cabeçalho `Idempotency-Key` é obrigatório:

```bash
HOJE=$(TZ=America/Sao_Paulo date +%F)
curl -i -u operador:$OPERADOR_SENHA \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: venda-$(date +%s)" \
  -d "{\"tipo\":\"CREDITO\",\"descricao\":\"Venda\",\"valorCentavos\":10000,\"dataReferencia\":\"$HOJE\"}" \
  http://localhost:8081/api/v1/lancamentos
```

Listar um período:

```bash
HOJE=$(TZ=America/Sao_Paulo date +%F)
ONTEM=$(TZ=America/Sao_Paulo date -d "yesterday" +%F)
curl -u consulta:$CONSULTA_SENHA \
  "http://localhost:8081/api/v1/lancamentos?inicio=$ONTEM&fim=$HOJE"
```

Consultar o movimento líquido de uma data:

```bash
curl -u consulta:$CONSULTA_SENHA \
  http://localhost:8081/api/v1/movimentos-diarios/$HOJE
```

Exportar o período em CSV:

```bash
curl -u consulta:$CONSULTA_SENHA \
  -o caixa.csv \
  "http://localhost:8081/api/v1/lancamentos/exportacao.csv?inicio=$ONTEM&fim=$HOJE"
```

As datas da API seguem o formato ISO (AAAA-MM-DD). Valores monetários são inteiros em centavos.

## O que os testes verificam

* O `201` só sai depois que a chave, o lançamento e o evento da outbox são gravados na mesma transação. Se a outbox falha, nenhuma das três tabelas guarda linhas.
* Repetir a chave com o mesmo conteúdo devolve a resposta original, mesmo depois que a data sai da janela de aceite.
* Repetir a chave com conteúdo diferente recebe `422`.
* Dois pedidos simultâneos com a mesma chave geram um lançamento e um evento.
* A janela de aceite vai de D−1 a D, pelo calendário de São Paulo. Datas anteriores a ontem e datas futuras são recusadas com `422`.
* A chave de idempotência é por estabelecimento, não por conta. Duas contas que usam a mesma chave não criam dois lançamentos.
* A conta de operador registra e lista. A conta de consulta lista e recebe `403` ao registrar. Credencial ausente ou inválida recebe `401`.

## Testes

```bash
cd servicos/lancamentos
mvn clean verify
```

Os testes de integração usam Testcontainers, então o Docker precisa estar em execução.

Os testes de carga (k6) e os resultados estão em `docs/05-operacao/`.

## Segurança

* A autenticação usa HTTP Basic com as contas de aplicação. No MVP1, isso roda sobre HTTP sem TLS e fica restrito à máquina de desenvolvimento.
* Senhas e segredos não ficam no repositório. Use variáveis de ambiente ou o cofre local de segredos.
* Os valores financeiros não aparecem nos logs.

## Limitações conhecidas do MVP1

* A fila roda em um único nó, sem replicação. A replicação fica para o MVP2.
* O estorno e a reconstrução completa da projeção estão fora deste incremento, conforme `docs/02-solucao/`.
* Não há expurgo automático dos lançamentos.
* Não há TLS nem JWT no ambiente local.

## Próximos passos

O plano de transição para a implantação de referência no Google Cloud, plataforma de nuvem escolhida, está em `docs/02-solucao/02-plano-de-transicao.md`.
