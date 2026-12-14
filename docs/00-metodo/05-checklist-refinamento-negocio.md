# Checklist — Refinamento de Negócio

Owner: Arquitetura
Status: vigente
Revisado em: 10/12/2026

Use ao receber uma ideia aprovada no Intake. O foco é transformar a ideia em um requisito de negócio claro (RF), com critério de aceite e localização no mapa de capacidades.

## 1. Registro

- [ ] O requisito está em 01-negocio/04-requisitos.md?
      - Se não: criar com ID novo (RF-XX / RNF-XX).
      - Se sim: confirmar que o ID está correto e único.
- [ ] A origem está registrada com:
      - solicitante (quem pediu);
      - motivação (que problema resolve);
      - data/contexto (quando e em que circunstância).
- [ ] Já existe requisito semelhante? (buscar por ID e por texto)
- [ ] Tem critério de aceite observável, em uma das formas:
      - comportamento (o que o sistema faz)
      - valor/limite mensurável (RNF)
      - contrato/interface (campo, código, formato)
      - ausência/restrição (o que o sistema não faz)
- [ ] O critério pode ser testado sem ambiguidade (número, código HTTP, campo, ausência de registro)?

## 2. Capacidade de Negócio, Domínio e Subdomínio

- [ ] O requisito mapeia para uma capacidade de negócio existente (Cs-01..Csn) em 01-negocio/02-capacidades.md?
      - Se sim: registrar o vínculo na tabela de rastreabilidade.
      - Se não: propor capacidade nova (Cs-0X) em 01-negocio/02-capacidades.md.
- [ ] A capacidade nova foi validada com a fonte da demanda (negócio/stakeholder) e registrada com revisor no histórico de 02-capacidades.md?
      *(Nota: A Arquitetura mapeia a capacidade para domínio, requisito e Building Block, mas não aprova a existência da capacidade de negócio.)*
- [ ] A capacidade está associada a um domínio (Dm1..Dmn) em 01-negocio/03-dominios.md?
- [ ] O domínio tem subdomínio (Sub1..Subn) que localiza o requisito?
- [ ] A cadeia Cs → Dm → Sub → requisito está ligada por ID na tabela de rastreabilidade?

## 3. Capacidade de Suporte (Transversal)

- [ ] O requisito aciona alguma capacidade de suporte (Csn-01..Csnn) de 02-solucao/01-arquitetura-alvo.md?
      - Se sim: qual? (Ex: Csn-01 Segurança, Csn-02 Dados).
      - Se não: siga para a seção 4.
- [ ] Se o requisito introduz uma nova capacidade de suporte, ela foi discutida com a Arquitetura e registrada no alvo?

## 4. Gate de Saída (Pronto para Solução)

- [ ] O requisito está claro, tem critério de aceite e está mapeado no negócio?
- [ ] Se sim, o requisito está "Refinado". Siga para o Checklist de Tecnologia (06-checklist-refinamento-tecnologia.md).
- [ ] Se não, devolver ao solicitante para complemento.

## Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | criação do documento | Arquitetura |