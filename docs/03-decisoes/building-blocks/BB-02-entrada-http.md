# BB-02 — Entrada HTTP e bloqueio de rotas

> **Tipo:** ABB (garantias) com SBB (implementação)
> **Domínio:** Tecnologia
> **Owner:** Michele Philemon da Paixão
> **Status:** vigente
> **Aplicação:** em uso
> **Versão do BB:** 0.2.0
> **Contrato:** rotas de negócio `/api/v1/...`, painel `/painel/`, conforme os `openapi.yaml` das specs 01 e 03
> **Revisado em:** 12/12/2026
> **Capacidade:** CT-02 Exposição das rotas (transversal, `docs/01-negocio/01-capacidades.md`)
> **Requisitos (drivers):** RNF-09 — segurança e exposição restrita, QA8 — cenário de exposição das rotas
> **Decisão:** ADR-004 — exposição de rotas, em `docs/03-decisoes/adr/ADR-004-exposicao-de-rotas.md`

---

## 1. ABB — O que o building block garante (contrato)

### Propósito
Expor as rotas de negócio e o painel à operação do caixa, e apenas eles, com um único ponto de entrada.

### Garantias verificáveis
- As rotas `/api/v1/...` e o painel `/painel/` recebem tráfego vindo da entrada.
- `/api/interna` e `/actuator` respondem `403` pela entrada.
- Uma rota não mapeada responde `404` pela entrada, antes de chegar à aplicação.
- A verificação de saúde dos destinos está prevista para o MVP2 (delta D1), não está implementada no MVP1.

### Interface publicada
- Contrato: as rotas de negócio dos `openapi.yaml` e o painel estático.
- Protocolo: HTTP no MVP 1, HTTPS a partir do MVP 2.
- Versionamento: semver. MAJOR muda caminho, método ou formato de resposta. MINOR adiciona rota. PATCH altera configuração interna.

### Dentro do escopo
- Roteamento por caminho e bloqueio de rotas internas e de gestão.

### Fora do escopo
- Autenticação e autorização, que pertencem ao BB-01.
- Certificados e regras de firewall do provedor, que pertencem à operação de implantação.
- Verificação de saúde dos destinos, prevista para o MVP2.

---

## 2. SBB — Como está implementado hoje

> Implementações são substituíveis. Trocar SBB não altera o ABB acima, desde que as garantias e a interface sejam preservadas.

| SBB | Status | Consumidor(es) | Notas |
|---|---|---|---|
| Nginx no Docker Compose, em `127.0.0.1:8081` | em uso | painel, operação local | MVP 1. HTTP restrito à máquina local. Sem verificação de saúde |
| Balanceador de aplicação gerenciado | candidato | — | MVP 2 (delta D1 — entrada gerenciada). Mapa de caminhos só para `/api/v1/...` e painel, e verificação de saúde |
| Acesso direto às aplicações na rede privada | alternativa | — | Descartado como entrada única |

### Dependências entre building blocks
- BB-01, para a identidade das rotas de negócio.

---

## 3. Requisitos atendidos (referência, não cópia)

> Fonte única: `docs/01-negocio/03-requisitos.md`. Este building block apenas rastreia.

| ID (04-requisitos.md) | Como o building block atende | Lacuna? |
|---|---|---|
| RNF-09 — autenticação e exposição restrita | Restringe a exposição às rotas permitidas | Sim: no MVP 1, sem TLS. A entrada de nuvem e a verificação de saúde ainda não estão implantadas |

---

## 4. Reuse Readiness

- [x] Interface publicada e versionada: o contrato são as rotas dos `openapi.yaml` e o painel
- [ ] Teste de contrato existe e passa: os cenários do painel (por exemplo, o cenário 8) são verificáveis, mas não são um teste automatizado
- [x] Consumidor de referência documentado: o painel de demonstração
- [x] Dependências externas isoladas: a troca do Nginx pelo balanceador não altera o contrato
- [x] Owner nomeado e ciente do papel de aprovação de bump MAJOR
- [x] Status do ciclo de vida atualizado

---

## 5. Consumidores conhecidos

| Projeto / Módulo | Versão do BB | Status | Notas |
|---|---|---|---|
| Controle de Caixa, painel de demonstração | 0.2.0 | em uso | Consumidor de referência |
| Controle de Caixa, Saldo diário | Não se aplica | Não se aplica | Destino da rota `/api/v1/movimentos-diarios`, sem versão própria do BB |

---

## 6. Histórico de mudanças de contrato

| Versão | Data | Tipo | Descrição | Aprovado por |
|---|---|---|---|---|
| 0.1.0 | 09/12/2026 | inicial | Entrada local com Nginx e bloqueio de rotas internas | Michele Philemon da Paixão |
| 0.2.0 | 12/12/2026 | MINOR | Verificação de saúde movida para o MVP2. Rota não mapeada explicitada como 404 pela entrada. Painel incluído na exposição. Saldo diário como destino da rota. | Michele Philemon da Paixão |
| 14/12/2026 | Revisão de rigor: status ajustado para vigente com aplicação em uso; garantia de 404 confirmada na configuração do Nginx (location / retorna 404) | Arquitetura |
| 14/12/2026 | Arquivo renomeado conforme a nomenclatura. Cabeçalho, status e referências atualizados. | Arquitetura |
