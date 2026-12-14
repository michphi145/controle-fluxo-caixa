# ADR-006. Autenticação e autorização da API

> **Status:** vigente. Ver [índice de decisões](../INDICE.md).
> **Aplicação:** em uso (MVP1).
> **Critérios:** Ct-02, Ct-05.
> **Relaciona-se com:** ADR-004 e QA8.

## Contexto

As APIs usam HTTP Basic com contas em memória. As senhas ficam guardadas como hash BCrypt e são validadas em cada requisição. No MVP local, o transporte ainda não tem TLS (ADR-004), e as senhas vêm de variáveis de ambiente, sem valores padrão no código de configuração.

## Alternativas

| Alternativa | Trade-off para o Controle de Caixa |
|---|---|
| **Basic Auth (adotada no MVP; com TLS na implantação)** | Simples, sem estado e sem gestão de token. Cada requisição valida a senha, o que custa CPU. Exige TLS, porque a credencial trafega a cada chamada. |
| **JWT assinado** | Permite expiração curta e não envia a senha em cada chamada. Adiciona uma chave de assinatura a proteger como segredo, exige mecanismo para revogar antes do vencimento e aumenta a complexidade. Não resolve sozinho o transporte sem TLS. É o mecanismo previsto para a evolução no MVP2. |
| **Basic Auth com cache de credencial validada** | Reduz o custo de BCrypt por requisição sem criar formato de token. Exige política de expiração do cache e invalidação ao trocar a senha. |

## Decisão

Basic Auth no MVP1. Na implantação local, sem TLS, o uso fica restrito à demonstração (limite da ADR-004). A escolha está implementada; a confirmação de latência pelo QA3 é um critério de revisão, não uma condição da decisão.

**Evolução para tokens (MVP2, planejada).** A autorização está estruturada para migrar para tokens, mas a migração não foi feita:

- Cada serviço tem uma única configuração de segurança. Ela concentra o mecanismo de credencial e as regras por rota.
- As regras de acesso são declarativas e baseadas em papéis (`OPERADOR`, `CONSULTA`).
- Os códigos de resposta (`401` e `403`) já estão definidos e testados.

Na migração, muda o mecanismo de credencial, de Basic para um token validado pelo Gateway. As regras por rota e os códigos de resposta permanecem. O código atual não emite nem valida tokens e não tem dependência de JWT.

## Consequências

Os segredos (senhas das contas e da conexão com o banco) saem do código e do Git e passam a vir de variáveis de ambiente. Na implantação, os segredos ficam em um gestor de segredos gerenciado e chegam às aplicações como variáveis de ambiente. Localmente, a operação define os valores antes de subir cada serviço.

**Credenciais de teste:** as credenciais usadas nos testes automatizados (`operador-local`, `consulta-local`, `caixa-local` e `rabbit-local`) continuam nas variáveis do surefire, no `pom.xml`. Elas são apenas para o ambiente de teste e não substituem os segredos de produção.

## Gatilhos para revisar a decisão

- Surgir cliente externo ou sistema que não deva guardar a senha.
- Algum requisito passar a exigir expiração de sessão.
- O QA3 mostrar que a validação de senha domina a CPU ou eleva a latência acima do limite.
- Passar a ser exigida revogação de acesso em prazo menor do que a troca de senha.

## Códigos de resposta

- `401`: credencial ausente ou inválida, nas rotas que aceitam autenticação.
- `403`: identidade autenticada sem permissão para a rota.
- Rotas internas e de gestão pela entrada pública: `403` pela borda, independentemente da credencial (ADR-004). Esse código não depende da autenticação.

## Contas e papéis no MVP1

No MVP1, as contas são `operador` (papel `OPERADOR`) e `consulta` (papel `CONSULTA`). Os dois serviços usam esse mesmo par.

- Lançamentos: o registro exige `OPERADOR`; a listagem aceita `OPERADOR` ou `CONSULTA`.
- Saldo diário: a consulta do movimento diário exige `OPERADOR` ou `CONSULTA`. Qualquer outra rota é negada.

Essas contas são de pessoas (operação e consulta), não identidades técnicas de integração. A conta `saldo`, do feed de teste, foi removida quando o RabbitMQ entrou no lugar do feed. A Consolidação precisará de uma identidade técnica própria para o recorte da reconstrução, provisionada no incremento desse recorte, com permissão restrita a essa integração. O teste positivo do QA8 fica para esse incremento.

## Evolução prevista no MVP2 (não vigente)

Esta seção descreve o que está planejado para o MVP2. Nenhum item abaixo está em uso no MVP1.

- **Gateway:** valida o token do usuário antes de encaminhar a requisição.
- **Integrações entre serviços:** usam identidades técnicas. O acesso às rotas internas exige a identidade da Consolidação.
- **Reenvio manual de falhas (F4):** identidade técnica dedicada, acionada pela equipe de operação. Pode ler e confirmar mensagens apenas na assinatura do tópico de falhas, e publicar apenas no tópico principal. Nenhum serviço a usa. A ficha do F4 registra quem executou o reenvio e a identidade técnica usada.

Se o modelo de identidades da GCP for fechado, ele deve ser registrado em uma ADR própria, com status `proposto`, e não nesta.

## Histórico

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | Criação do documento | Arquitetura |
| 12/12/2026 | Conta `saldo` removida (feed substituído pelo RabbitMQ). Identidade técnica da Consolidação fica para o incremento do recorte. Status alterado para Definida. Latência do QA3 como critério de revisão. Credenciais de teste no surefire registradas. | Arquitetura |
| 12/12/2026 | Identidade técnica de reenvio manual da mensagem do tópico de falhas (F4, MVP2), com permissão restrita à assinatura de falhas e ao tópico principal. | Arquitetura |
| 14/12/2026 | Status ajustado para vigente, com aplicação em uso, e critérios Ct citados. Evolução para tokens separada como planejada (MVP2). Descrição da consulta do Saldo corrigida: a rota exige papel `OPERADOR` ou `CONSULTA`. | Arquitetura |
| 14/12/2026 | Arquivo renomeado conforme a nomenclatura. Cabeçalho, status e referências atualizados. | Arquitetura |
