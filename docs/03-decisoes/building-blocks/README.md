# Building blocks

Cada documento desta pasta descreve um building block do Controle de Caixa: o que ele oferece (contrato), como está implementado hoje, o que pode substituí-lo e quando trocar.

Os building blocks nascem das capacidades transversais definidas em `docs/01-negocio/01-capacidades.md`. Os requisitos são os drivers. As decisões técnicas que justificam cada building block ficam em `docs/02-solucao/01-arquitetura-alvo.md`, nas ADRs de ADR-001 a ADR-006 (decisões de arquitetura). Os drivers são os requisitos definidos em `04-requisitos.md`: RF (funcional), RNF (não funcional), DC (decisão do case), RN (regra de negócio) e QA (cenário de aceite).

| Building block | Tema | Capacidade | Drivers (requisitos) | Decisão | Situação |
|---|---|---|---|---|---|
| [BB-01](BB-01-autenticacao.md) | Identidade e credencial de serviço | CT1 Identidade e acesso | RF-11, RNF-09 | ADR-006 | vigente, em uso (Lançamentos e Saldo diário) |
| [BB-02](BB-02-entrada-http.md) | Entrada HTTP e bloqueio de rotas | CT-02 Exposição das rotas | RNF-09, QA8 | ADR-004 | vigente, em uso no MVP1 (Nginx local); alvo: balanceador gerenciado |
| [BB-03](BB-03-feed-por-cursor.md) | Canal de entrega das movimentações | CT3 Integração de eventos | RF-05, RNF-01, RNF-04, RNF-06, DC1 | ADR-002 | obsoleto, arquivado em `archive/` (alternativa validada, não adotada) |
| [BB-04](BB-04-projecao-de-consulta.md) | Projeção de consulta e reconstrução | CAP2 (domínio, não transversal) | RF6 a RF9, RF12, RNF2, RNF3, DC2, DC3 | ADR-003 | vigente, em uso (projeção derivada; reconstrução fora do escopo) |
| [BB-05](BB-05-backup-e-restauracao.md) | Cópias de segurança e restauração | CT-04 Persistência e recuperação | RF-10, RNF-10, RNF-11, DC4, QA2 | Sem ADR própria | proposto, não iniciada no MVP 1. Teste de restauração no MVP 2 |
| BB-06 (a criar) | Observabilidade e alertas | CT5 Observabilidade e alertas | RNF-12, QA7 | A definir | Não criado. Depende do plano de verificação do alerta (spec 04) |

Modelo de cada documento: template de building block com versão, owner, status, garantias verificáveis, SBB atual, requisitos rastreados, checklist de reuso, consumidores e histórico de contrato. Seções sem conteúdo no momento ficam com **Não se aplica**, para que o building block esteja pronto quando o projeto precisar delas.

## Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 14/12/2026 | Revisão de rigor: BB-01 aponta para ADR-006; referência de requisitos corrigida para 03-requisitos.md; situação no vocabulário da governança; BB-03 arquivado. | Arquitetura |
| 14/12/2026 | Arquivo renomeado conforme a nomenclatura. Cabeçalho, status e referências atualizados. | Arquitetura |
