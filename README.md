# Controle de Caixa: primeiro incremento

Este incremento registra e lista lançamentos, com idempotência por chave. O contrato está em `specs/01-lancamentos/spec.md` e `specs/01-lancamentos/openapi.yaml`. O saldo diário (feed por cursor e projeção) entra no incremento seguinte.

## Pré-requisitos

- Java 21
- Maven 3.9 ou superior
- Docker e Docker Compose

## Subir o banco

Na raiz do projeto:

```bash
docker compose up -d
```

O PostgreSQL 16 fica em `localhost:5432`, com o banco `lancamentos`, usuário e senha `lancamentos`.

Se o volume local já tiver sido migrado com uma versão anterior da V2 (chave por conta), recrie o banco antes de subir a aplicação:

```bash
docker compose down -v && docker compose up -d
```

## Rodar os testes

Os testes de integração usam Testcontainers, então o Docker precisa estar em execução:

```bash
cd servicos/lancamentos
mvn test
```

## Iniciar a aplicação

```bash
cd servicos/lancamentos
mvn spring-boot:run
```

A aplicação sobe em `http://localhost:8080`. O Flyway aplica as migrações V1 (lançamento e outbox) e V2 (idempotência) na primeira execução.

## Contas locais

| Conta | Senha padrão | Permissões |
|---|---|---|
| `operador` | `operador-local` | Registra e lista |
| `consulta` | `consulta-local` | Lista. Registro retorna `403` |

As senhas podem ser trocadas pelas variáveis `OPERADOR_SENHA` e `CONSULTA_SENHA`. O HTTP sem TLS vale só para este ambiente local (RF11 e RNF9).

## Exemplos de chamadas

Registrar um crédito. O cabeçalho `Idempotency-Key` é obrigatório:

```bash
HOJE=$(TZ=America/Sao_Paulo date +%F)
curl -i -u operador:operador-local \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: venda-$(date +%s)" \
  -d "{\"tipo\":\"CREDITO\",\"descricao\":\"Venda\",\"valorCentavos\":10000,\"dataReferencia\":\"$HOJE\"}" \
  http://localhost:8080/api/v1/lancamentos
```

Repetir o mesmo comando devolve a mesma resposta, sem criar outro lançamento. Trocar o valor mantendo a chave devolve `422`.

Listar um período:

```bash
HOJE=$(TZ=America/Sao_Paulo date +%F)
ONTEM=$(TZ=America/Sao_Paulo date -d "yesterday" +%F)
curl -u consulta:consulta-local \
  "http://localhost:8080/api/v1/lancamentos?inicio=$ONTEM&fim=$HOJE"
```

## O que este incremento verifica

Os testes estão em `LancamentosTest`, que o `mvn test` executa pelo padrão do Surefire:

- O `201` só sai depois que a chave, o lançamento e o evento da outbox são gravados na mesma transação. Se a outbox falha, nenhuma das três tabelas guarda linhas (`falhaNaOutboxDesfazLancamentoEChave`).
- Repetir a chave com o mesmo conteúdo devolve a resposta original, mesmo depois que a data sai da janela (`mesmaChaveMesmoConteudoDevolveAOriginal` e `repeticaoAposJanelaDevolveOriginal`).
- Repetir a chave com conteúdo diferente recebe `422` (`mesmaChaveConteudoDiferenteRecusa`).
- Dois pedidos simultâneos com a mesma chave geram um lançamento e um evento (`pedidosSimultaneosComMesmaChave`).
- A janela de DC2 aceita de D−1 a D, pelo calendário de São Paulo, e recusa D−2 e datas futuras com `422` (`janelaAceitaOntemERecusaAnteontemEFuturo`).
- A chave de idempotência é escopada pelo estabelecimento. Duas contas que usam a mesma chave não criam dois lançamentos (`chaveEhPorEstabelecimentoNaoPorConta`).
- A conta de operador registra e lista. A conta de consulta lista e recebe `403` ao registrar. Credencial ausente ou inválida recebe `401`.

## Fora deste incremento

- Estorno (RF4, RN2), feed por cursor, projeção do saldo diário e reconstrução.
- TLS no ambiente local e JWT (RF11 e RNF9).
- Isolamento por comerciante, que só é exigido se o produto atender mais de um comerciante (RF11 e RNF9).
- Tela do caixa e Nginx.
