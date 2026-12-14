# ADR-004. Exposição de rotas

> **Status:** vigente. Ver [índice de decisões](../INDICE.md).
> **Aplicação:** em uso (MVP1).
> **Critérios:** Ct-02, Ct-05.
> **Relaciona-se com:** QA8 e ADR-006.

## Contexto

O caixa só deve acessar as rotas de negócio. As rotas internas (`/api/interna`) e de gestão (`/actuator`) não podem ser alcançadas por quem usa a entrada pública, mesmo com credencial válida.

## Alternativas

| Alternativa | Trade-off para o Controle de Caixa |
|---|---|
| **Acesso direto aos serviços** | Menos componentes, mas cada serviço precisa recusar as rotas internas por conta própria. A exposição depende de cada serviço estar correto. |
| **Proxy reverso no MVP1 (Nginx)** | Simula a fronteira no ambiente local com pouco custo. Recusa `/api/interna` e `/actuator` antes de chegar aos serviços. Não é a entrada de produção. |
| **Gateway de API gerenciado no MVP2** | Centraliza o roteamento por caminho e a terminação HTTPS, com custo próprio. Para teste e estimativa, o provedor de referência é o Google Cloud. |

## Decisão

- **MVP1:** O Nginx encaminha as rotas de negócio e responde `403` às rotas internas e de gestão, sem considerar a credencial. A recusa é anterior à autenticação.
- **MVP2:** O Gateway de API gerenciado faz o mesmo papel com HTTPS. A resposta esperada do Gateway fica registrada no QA8 e é testada separadamente.

## Limite conhecido

O MVP1 local não tem TLS. A credencial trafega em texto claro na rede local, o que é aceito apenas para a demonstração (ver ADR-006).

## Consequências

A borda não substitui a autorização dos serviços. As rotas internas continuam exigindo credencial de integração, conforme a ADR-006.

## Histórico

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | Criação do documento | Arquitetura |
| 12/12/2026 | Status alterado para Definida (implementada no MVP1). | Arquitetura |
| 14/12/2026 | Status ajustado para vigente, com aplicação em uso, e critérios Ct citados. | Arquitetura |
| 14/12/2026 | Arquivo renomeado conforme a nomenclatura. Cabeçalho, status e referências atualizados. | Arquitetura |
