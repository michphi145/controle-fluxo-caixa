# Governança dos Documentos — Controle de Caixa

**Descrição:** Define as regras de ciclo de vida, propriedade, versionamento, rastreabilidade e aprovação para todos os artefatos do projeto.

Owner: Arquitetura
Status: vigente
Revisado em: 10/12/2026

## 1. Fluxo de Vida da Demanda

O ciclo de vida da demanda (da ideia bruta até a alocação em uma entrega) está mapeado no diagrama:

`05-diagramas/01-negocio/01-fluxo-de-demandas.mmd`

As regras normativas que regem esse fluxo estão detalhadas abaixo.

## 2. Fonte de dados

Cada documento é fonte de verdade de uma coisa. Os demais referenciam, não copiam.

- **00-contexto.md** → fronteira, atores, stakeholders
- **02-capacidades.md** → capacidades Cn (negócio) e Csn (suporte)
- **03-dominios.md** → contextos, glossário de negócio
- **04-requisitos.md** → RF/RNF
- **01-intake-de-demandas.md** → ideias e solicitações brutas
- **00-racional-solucao.md** (em `02-solucao/`) → premissas de valor e critérios Ct-01..Ct-n
- **01-arquitetura-alvo.md** → visão, temas transversais, reuso
- **02-plano-de-transicao.md** → entregas, critérios de aceite
- **03-requisitos-nao-alocados.md** → requisitos prontos sem entrega
- **adr/** → uma decisão pontual
- **building-blocks/** → contrato (ABB) + implementação (SBB)
- **evidencias/** → prova datada de execução

**Regra:** Se dois documentos dizem a mesma frase, um está errado. Escolha a fonte e transforme o outro em link.

### 2.1 ADR vs Building Block

ADR responde "por que decidimos assim?". Building Block responde "o que é garantido e como está implementado?".

| Dimensão | ADR | Building Block |
|---|---|---|
| Pergunta | Por que esta decisão? | O que garante e como está feito? |
| Natureza | Decisão pontual | Capacidade reutilizável |
| Conteúdo | contexto, decisão, alternativas, consequências | ABB (garantias, interface) + SBB (produto/stack) |
| Muda quando | a decisão é revista (novo ADR) | a garantia (ABB) ou a implementação (SBB) muda |
| Não é | contrato nem implementação | decisão nem histórico de por quê |

**Teste rápido:**
1. Explica por que escolhemos X e não Y? → ADR.
2. Descreve o que um consumidor pode assumir do bloco? → ABB.
3. Descreve qual produto/stack realiza a garantia? → SBB.

O ADR decide; o Building Block entrega. Um cita o outro, nenhum copia o outro. Se a frase responder a mais de uma pergunta, ela está no documento errado — ou precisa ser dividida.

## 3. Dono

| Pasta / Documento | Dono | Responsabilidade |
|---|---|---|
| 01-negocio/ | Arquitetura | requisitos, capacidades, stakeholders |
| 02-solucao/ | Arquitetura | racional, alvo, plano de transição, backlog |
| adr/ | Arquitetura | ADRs |
| building-blocks/ | Arquitetura | mudança de contrato (ABB) |
| 04-metodo/ (agora 00-metodo/) | Arquitetura | processo e governança |
| 05-operacao/ (agora 04-operacao/) | Arquitetura | checklists e evidências |

"Arquitetura" é papel; o histórico de revisão registra a pessoa que revisou.

## 4. Status e Ciclo de Vida

Esta seção define como os artefatos evoluem no projeto. Cada transição de status exige três coisas: **o critério de validação** (o que precisa ser verdade), **o benefício esperado** (por que mudamos o status) e **quem aprova**. Nenhuma transição é registrada no `INDICE.md` sem a prova documentada.

### 4.1 As Três Dimensões de Estado

Para garantir clareza semântica e evitar ambiguidade nos metadados, o projeto separa três conceitos de estado distintos:

1. **Status do Requisito (Fluxo de Trabalho):** `rascunho` → `refinado` → `planejado` → `entregue` → `substituído` / `descontinuado`. Registrado em `01-negocio/04-requisitos.md`.
2. **Status do Artefato (Vigência):** `proposto` → `vigente` → `obsoleto`. Registrado em `building-blocks/` e `adr/`.
3. **Campo Aplicação (Execução):** `em uso` | `não iniciada` | `encerrada`. Usado exclusivamente em Building Blocks e ADRs, como metadado de operação.

### 4.2 Ciclo de Vida: Building Block (BB)

**Transição: `proposto` → `vigente`**
- **Critério de validação:** O checklist de Reuse Readiness está 100% completo (interface publicada, teste de contrato passa, consumidor de referência documentado).
- **Benefício:** O bloco agora pode ser consumido de forma segura por outros projetos.
- **Aprovação:** Arquitetura.
- **Ação no Repositório:** Atualizar o status no cabeçalho do BB e incluir a linha no `INDICE.md`.

**Transição: `vigente` → `obsoleto`**
- **Critério de validação:** O último consumidor migrou para outra solução OU o bloco foi substituído por um novo.
- **Benefício:** A pasta não acumula blocos mortos, mantendo a leitura limpa.
- **Aprovação:** Arquitetura.
- **Ação no Repositório:** Mover o arquivo do BB para `building-blocks/archive/`, remover a linha do `INDICE.md` e registrar a justificativa no histórico.

*(Campo Aplicação: `em uso` | `não iniciada` | `encerrada`).*

### 4.3 Ciclo de Vida: ADR (Architecture Decision Record)

**Transição: `proposto` → `vigente`**
- **Critério de validação:** A revisão foi concluída. O ADR **deve** citar o critério (Ct-01..Ct-n) de `02-solucao/00-racional-solucao.md` que sustenta a decisão.
- **Benefício:** A decisão deixa de ser uma "conversa" e se torna uma regra rastreável.
- **Aprovação:** Arquitetura.

**Transição: `proposto` → `rejeitado`**
- **Critério de validação:** A alternativa foi discutida e descartada, com justificativa registrada no corpo do ADR.
- **Benefício:** Evita que a mesma alternativa volte à mesa sem novos fatos.
- **Aprovação:** Arquitetura.

**Transição: `proposto` → `adiado`**
- **Critério de validação:** O campo `Condição de revisão` está preenchido com uma condição verificável ou data ISO.
- **Benefício:** A decisão não é forçada sem o contexto necessário; fica aguardando o gatilho.
- **Aprovação:** Arquitetura.

**Transição: `adiado` → `proposto`**
- **Critério de validação:** A condição de revisão foi atendida ou a data agendada chegou.
- **Benefício:** O ADR volta para a mesa de discussão no tempo certo.
- **Aprovação:** Arquitetura.
- **Prova:** Registro datado no histórico do ADR informando o que disparou a revisão.

**Transição: `vigente` → `substituído por ADR-NNN`**
- **Critério de validação:** Um novo ADR (NNN) foi aceito e substitui formalmente este.
- **Benefício:** A decisão em vigor é sempre única, sem ambiguidade de qual ADR seguir.
- **Aprovação:** Arquitetura.
- **Ação no Repositório:** Adicionar referência cruzada nos dois ADRs (antigo e novo). Mover o antigo para `adr/archive/`. Remover do `INDICE.md`.

**Transição: `vigente` → `obsoleto`**
- **Critério de validação:** A razão da decisão deixou de existir (o problema foi resolvido, o componente foi removido, ou o contexto mudou).
- **Benefício:** O histórico continua acessível no archive, mas não polui o índice de decisões ativas.
- **Aprovação:** Arquitetura.
- **Ação no Repositório:** Justificar no corpo do ADR. Mover para `adr/archive/`. Remover do `INDICE.md`.

### 4.4 Ciclo de Vida: Documentos de Método e Governança

**Transição: `vigente` → `obsoleto`**
- **Critério de validação:** O documento foi substituído por uma versão nova ou não é mais usado pelo processo.
- **Benefício:** O time consulta sempre a versão atual, sem risco de ler regras antigas.
- **Aprovação:** Arquitetura.
- **Ação:** Mover o arquivo para a pasta `archive/` e registrar a data de substituição.

### 4.5 Ciclo de Vida: Plano de Transição (MVP)

**Transição: `vigente` → `obsoleto`**
- **Critério de validação:** A transição descrita no plano foi concluída (as entregas foram entregues).
- **Benefício:** O plano não é confundido com o estado atual do sistema; o foco passa a ser o próximo MVP.
- **Aprovação:** Arquitetura.

### 4.6 Regras Complementares de Status

**Regra da Condição de Revisão (ADR Adiado):**
O campo `Condição de revisão` só aceita condições mensuráveis.
- **Aceito:** "repositório recebe ≥1 contribuição externa", "2026-06-09", "≥3 falhas de validação em 30 dias".
- **Não aceito:** "quando fizer sentido", "se o time crescer", "quando houver demanda".

**Regra do Índice:**
O `INDICE.md` lista **apenas** artefatos com status `proposto`, `adiado` ou `vigente`.
- Artefatos `substituído` ou `obsoleto` vão para a pasta `archive/` e **não** ocupam linha no índice.
- O campo `Aplicação` é apenas uma coluna informativa. Um artefato `vigente` com aplicação `não iniciada` **fica** no índice. Um artefato `substituído` com aplicação `em uso` **não fica**.

## 5. Versionamento

| Mudança | Tipo de Bump |
|---|---|
| Quebra contrato | MAJOR (v1 → v2) |
| Aditivo compatível | MINOR (v1.0 → v1.1) |
| Interno | PATCH (v1.0.0 → v1.0.1) |

O `info.version` do `openapi.yaml` segue o contrato do ABB, não a implementação. Trocar SBB não muda a versão da API se o contrato for o mesmo.

## 6. Formato de data

- No texto: `10/12/2026`
- Em nome de arquivo de evidência: `2026-12-10` (ISO)
- Em campo de ordenação: `2026-12-10` (ISO)

Em `evidencias/`, a data ISO completa fica no nome do arquivo, mesmo com hierarquia ano/mês na pasta. A hierarquia é para navegação; o nome é para referência fora da pasta.

Se a ordenação depende da data, use ISO em algum campo.

## 7. Referência a documento

No texto, referência sem barra inicial, caminho relativo a `docs/`:

`01-negocio/04-requisitos.md`

Para requisito específico, cite o ID antes do caminho:

`RF-03 (01-negocio/04-requisitos.md)`

Não usar barra inicial: `/arquivo` quebra no GitHub Pages.

## 8. Governança de decisão

### 8.1 Stakeholders

| Stakeholder | Interesse / preocupação | Classe | O que consome |
|---|---|---|---|
| Banca avaliadora | Critério de decisão, rastreabilidade e método | Keep Informed | README, arquitetura-alvo, ADRs, 00-metodo/ |
| Arquitetura | Consistência, reuso e rastreabilidade | Key Player | Todos os documentos |
| Consumidor futuro do repositório | O que é garantido e como usar | Keep Informed | Building Blocks, 04-requisitos |
| Par revisor (se houver) | Validar método e decisões | Keep Satisfied | 00-metodo/, ADRs |

**Classe:**
- `Key Player` = decide ou é afetado diretamente pelo artefato.
- `Keep Satisfied` = é consultado antes da decisão (validação prévia).
- `Keep Informed` = lê e avalia depois; não altera o artefato.

A banca avalia depois e não altera: `Keep Informed`.

### 8.2 Quem decide o quê

R = Responsável (executa) · A = Aprovador (responde pela decisão) · C = Consultado · I = Informado

| Decisão | R | A | C | I |
|---|---|---|---|---|
| Criar ou alterar requisito (04-requisitos) | Arquitetura | Arquitetura | — | Consumidor futuro |
| Aceitar ADR | Arquitetura | Arquitetura | — | Banca |
| Promover Building Block a vigente | Arquitetura | Arquitetura | — | Consumidor futuro |
| Mudar método ou governança | Arquitetura | Arquitetura | — | Banca |
| Declarar entrega concluída | Arquitetura | Arquitetura | — | Banca |

R e A coincidem porque o projeto tem uma única função de decisão (Arquitetura). Quando houver segundo decisor, a coluna A muda sem alterar o resto.

A banca aparece apenas em I (Informado): ela avalia a solução depois, não participa da decisão nem altera o artefato.

### 8.3 Aprovação e Evidência

A aprovação de qualquer transição de status é formalizada no histórico de revisão do documento, usando o padrão `Data | O que mudou | Aprovador`.

- **Aprovador:** O papel definido na tabela 8.2 (Arquitetura). O histórico registra o nome da pessoa que exerceu o papel.
- **Evidência:** A linha do histórico é a prova de que a transição ocorreu. Sem essa linha, o status no cabeçalho é considerado inválido.
- **Exemplo de registro:** `10/12/2026 | 403 removido do escopo (movido para BB-02) | Arquitetura`

### 8.4 O que não faz parte da governança

- Comitê de arquitetura com reuniões periódicas.
- Atas de reunião ou registro de pauta.
- Stakeholders fictícios para simular estrutura organizacional.
- Documento separado de governança que duplique esta seção.
- Aprovação por pessoa que não consome nem decide o artefato.

A governança existe para registrar quem responde por cada decisão, não para simular uma organização que o projeto não tem.

## 9. Regra de ouro

Um documento só existe se responde a uma pergunta que nenhum outro responde. Se uma seção puder ser substituída por um link, substitua.

## 10. Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | criação do documento | Arquitetura |