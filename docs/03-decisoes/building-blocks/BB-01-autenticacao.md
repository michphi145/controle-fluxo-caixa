# BB-01 — Identidade e credencial de serviço

> **Tipo:** ABB (garantias) com SBB (implementação)
> **Domínio:** Aplicação
> **Owner:** Michele Philemon da Paixão
> **Status:** vigente
> **Aplicação:** em uso
> **Versão do BB:** 1.0.0
> **Contrato:** HTTP Basic configurado no `SegurancaConfig`. Não há interface Java pública no MVP1.
> **Revisado em:** 12/12/2026
> **Capacidade:** CT-1 Identidade e acesso (transversal, `docs/01-negocio/01-capacidades.md`)
> **Requisitos (drivers):** RF-11 — autenticação e autorização, RNF-09 — segurança e exposição restrita
> **Decisão:** ADR-006 — autenticação da API, em `docs/03-decisoes/adr/ADR-006-autenticacao-da-api.md`

---

## 1. ABB — O que o building block garante (contrato)

### Propósito
Garantir que toda chamada às rotas de negócio seja feita por um chamador identificado, com papéis verificados.

### Garantias verificáveis
- Toda rota de negócio exige identidade. Chamada sem identidade recebe `401`.
- Um chamador identificado sem o papel exigido recebe `403`.
- Na aplicação, uma rota não mapeada que chega ao `SegurancaConfig` recebe `403` para quem está autenticado e `401` para quem não está. Esta garantia vem da configuração (`denyAll`) e não tem teste automatizado próprio.
- A borda Nginx responde `404` para rotas não mapeadas, antes de chegar à aplicação (BB-02).
- A credencial é aplicada a cada chamada.

### Interface publicada
- Não há interface Java pública no MVP1. A credencial é HTTP Basic, configurada no `SegurancaConfig`.
- Protocolo: HTTP, com cabeçalho de autorização.
- Versionamento: semver sobre a configuração. MAJOR muda o esquema de autenticação. MINOR adiciona papel. PATCH corrige comportamento interno.

### Dentro do escopo
- Identificação do chamador e verificação de papéis (`OPERADOR`, `CONSULTA`).

### Fora do escopo
- Cadastro, recuperação e troca de senha de usuários.
- Gestão e armazenamento dos segredos, que pertencem à operação.
- Certificados TLS, que pertencem ao BB-02.
- Identidade técnica da Consolidação para o recorte da reconstrução, que entra no incremento do recorte (ADR-006).

---

## 2. SBB — Como está implementado hoje

> Implementações são substituíveis. Trocar SBB não altera o ABB acima, desde que as garantias e a interface sejam preservadas.

| SBB | Status | Consumidor(es) | Notas |
|---|---|---|---|
| Basic Auth com contas em memória (Lançamentos, `SegurancaConfig`) | em uso | painel, operação | Senhas com hash BCrypt, lidas de variáveis de ambiente |
| `BasicCredencialDeServico` (Saldo diário) | retirado no passo 5 | `FeedClient` | Feed de teste, substituído pelo RabbitMQ |
| Provedor de identidade com JWT | candidato | — | Gatilhos no ADR-006. Não adotado no MVP |

### Dependências entre building blocks
- BB-02, para TLS e roteamento das rotas de negócio. A credencial trafega em texto puro sem TLS.

---

## 3. Requisitos atendidos (referência, não cópia)

> Fonte única: `docs/01-negocio/04-requisitos.md`. Este building block apenas rastreia.

| ID (03-requisitos.md) | Como o building block atende | Lacuna? |
|---|---|---|
| RF-11 — autenticação e autorização | Papéis verificados por rota | Não |
| RNF-09 — autenticação e exposição restrita | Autenticação e restrição de exposição | Sim: TLS e segredos fora do código ainda não estão implantados (delta D2 — TLS na entrada e delta D3 — segredos no gestor do MVP 2) |

---

## 4. Reuse Readiness

- [x] Interface publicada e versionada: a configuração está registrada no `SegurancaConfig` e no OpenAPI (401/403)
- [x] Teste de contrato existe e passa: `semCredencialRecebe401` nos dois serviços, `contaDeConsultaListaMasNaoRegistra` (403) no Lançamentos e `contaSemPermissaoRecebe403` (403) no Saldo diário
- [x] Consumidor de referência documentado: o Saldo diário (histórico) e o painel
- [x] Dependências externas isoladas: a credencial fica atrás da configuração
- [x] Owner nomeado e ciente do papel de aprovação de bump MAJOR
- [x] Status do ciclo de vida atualizado

---

## 5. Consumidores conhecidos

| Projeto / Módulo | Versão do BB | Status | Notas |
|---|---|---|---|
| Controle de Caixa, Saldo diário | 0.1.0 | retirado | Feed substituído pelo RabbitMQ |
| Controle de Caixa, painel de demonstração | 0.2.0 | em uso | Consome a API com credencial de consulta |

---

## 6. Histórico de mudanças de contrato

| Versão | Data | Tipo | Descrição | Aprovado por |
|---|---|---|---|---|
| 0.1.0 | 09/12/2026 | inicial | Interface `CredencialDeServico` e implementação Basic | Michele Philemon da Paixão |
| 1.0.0 | 12/12/2026 | MAJOR | Interface Java removida (sem uso no MVP1). Credencial HTTP Basic no `SegurancaConfig`. Conta `saldo` retirada. | Michele Philemon da Paixão |
| 14/12/2026 | Revisão de rigor: status ajustado para vigente com aplicação em uso; garantia de rota não mapeada marcada como sem teste próprio | Arquitetura |
| 14/12/2026 | Arquivo renomeado conforme a nomenclatura. Cabeçalho, status e referências atualizados. | Arquitetura |
