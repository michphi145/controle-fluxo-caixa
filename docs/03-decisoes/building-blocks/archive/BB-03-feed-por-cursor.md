# BB-03 — Canal de entrega das movimentações (feed por cursor)

> **Tipo:** ABB (garantias) com SBB (implementação)
> **Domínio:** Aplicação
> **Owner:** Michele Philemon da Paixão
> **Status:** obsoleto. Substituto: ADR-002 (RabbitMQ no MVP1 e Pub/Sub no MVP2). Aplicação: encerrada. Alternativa validada e não adotada; retirado de Lançamentos no passo 1 do plano e do Saldo diário no passo 5.
> **Versão do BB:** 0.1.0
> **Contrato:** `specs/02-feed-por-cursor/openapi.yaml` (histórico)
> **Revisado em:** 12/12/2026
> **Capacidade:** CT-03 Integração de eventos (transversal, `docs/01-negocio/01-capacidades.md`)
> **Requisitos (drivers):** RF-05, RNF-01, RNF-04, RNF6, DC-01
> **Decisão:** ADR-002 — canal de entrega, em `docs/03-decisoes/adr/ADR-002-canal-de-entrega.md` (decidida: RabbitMQ no MVP1).

---

## 1. ABB — O que o building block garante (contrato)

### Propósito
Entregar a um consumidor, em ordem e sem lacunas, as movimentações registradas, de modo que ele possa avançar um cursor sem perder nem duplicar efeitos.

### Garantias verificáveis
- Cada movimentação recebe uma posição sequencial, gravada na mesma transação do registro.
- Uma transação desfeita não deixa posição gravada, nem lacuna.
- A leitura a partir de `apos=0` devolve os eventos em ordem crescente de posição, até `limite`.
- `limite` fora do intervalo de 1 a 500 recebe `400`. Ausente, usa 100.
- Sem posições posteriores ao cursor, a resposta é `200` com lista vazia.

### Interface publicada (histórica)
- Contrato: `specs/02-feed-por-cursor/openapi.yaml`, rota `GET /api/interna/v1/lancamentos/feed`.
- Protocolo: HTTP com JSON, acessível só pela rede interna.
- Versionamento: semver. A rota foi removida no passo 1 do plano.

### Dentro do escopo
- Leitura paginada pelo cursor.

### Fora do escopo
- Entrega ativa (envio pelo produtor) e reenvio de mensagens.
- O RabbitMQ foi adotado no MVP1 (ADR-002). O feed é a alternativa validada.

---

## 2. SBB — Como está implementado hoje

> Implementações são substituíveis. Trocar SBB não altera o ABB acima, desde que as garantias e a interface sejam preservadas.

| SBB | Status | Consumidor(es) | Notas |
|---|---|---|---|
| Feed por cursor sobre PostgreSQL (`contador_feed` e `evento_outbox`) | obsoleto | Saldo diário, até o passo 5 | Validado em execução. Removido no passo 1. |
| Broker de mensagens (RabbitMQ) | em uso | Movimento diário (passo 4) | Decisão da ADR-002 |

### Dependências entre building blocks
- BB-01, para a credencial de serviço que o consumidor apresenta (retirada com o feed).

---

## 3. Requisitos atendidos (referência, não cópia)

> Fonte única: `docs/01-negocio/04-requisitos.md`. Este building block apenas rastreia.

| ID (03-requisitos.md) | Como o building block atende | Lacuna? |
|---|---|---|
| RF-05, RF-08, RF-12 (referenciados na spec 03) | Entrega ordenada e sem lacunas, base do saldo | Não |
| RNF-01, RNF-05, RNF-06 (referenciados na spec 03) | Efeito único por evento, com cursor avançado na mesma transação | Não |

---

## 4. Reuse Readiness

- [x] Interface publicada e versionada: `openapi.yaml` da spec 02 (histórico)
- [ ] Teste de contrato da alternativa (`FeedTest`, 11 testes): resultado a confirmar, porque o arquivo não está na cópia de código revisada
- [x] Consumidor de referência documentado: o Saldo diário (histórico)
- [x] Dependências externas isoladas: o consumidor só enxergava a interface
- [x] Owner nomeado e ciente do papel de aprovação de bump MAJOR
- [x] Status do ciclo de vida atualizado

---

## 5. Consumidores conhecidos

| Projeto / Módulo | Versão do BB | Status | Notas |
|---|---|---|---|
| Controle de Caixa, Saldo diário | 0.1.0 | obsoleto | Feed removido no passo 5 do plano; o canal atual é o RabbitMQ |

---

## 6. Histórico de mudanças de contrato

| Versão | Data | Tipo | Descrição | Aprovado por |
|---|---|---|---|---|
| 0.1.0 | 09/12/2026 | inicial | Feed por cursor com posição sequencial e leitura paginada | Michele Philemon da Paixão |
| 0.1.1 | 12/12/2026 | obsoleto | Alternativa validada, não adotada. Removido do código. | Michele Philemon da Paixão |
| 14/12/2026 | Revisão de rigor: arquivado em archive/ por obsolescência; classes Java do feed removidas do código, com migrações V3 e V4 mantidas como histórico | Arquitetura |
| 14/12/2026 | Arquivo renomeado conforme a nomenclatura. Cabeçalho, status e referências atualizados. | Arquitetura |
