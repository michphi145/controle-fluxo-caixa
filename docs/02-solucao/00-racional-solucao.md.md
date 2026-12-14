# Racional da Solução — Controle de Caixa

**Descrição:** Define as premissas de valor e os critérios transversais (Ct-01..Ct-n) que sustentam as decisões de arquitetura e os ADRs.

Owner: Arquitetura
Status: vigente
Revisado em: 10/12/2026

## 1. Premissas de Valor

- **Proporcionalidade ao problema:** O esforço de engenharia e a complexidade tecnológica devem ser proporcionais ao volume de dados, à criticidade do negócio e ao orçamento. A arquitetura não deve usar tecnologia apenas por novidade (hype).
- **Valor acima de Tecnologia:** A solução deve resolver o problema de negócio com o menor custo total de propriedade (TCO) possível, evitando complexidade que não gere valor direto.
- **Suficiência Operacional:** A arquitetura deve atender aos requisitos funcionais e não funcionais com o menor número possível de componentes móveis, facilitando a operação e a manutenção.
- **Contrato é mais importante que implementação:** O que garantimos (ABB) sobrevive à troca de tecnologia (SBB).

## 2. Critérios Transversais (Ct-01..Ct-n)

- **Ct-01 — Contrato antes de implementação.** Nenhuma escolha de tecnologia (SBB) é feita antes de a interface (ABB) estar definida e versionada.
- **Ct-02 — Decisão que dói se for refeita vira ADR.** Se a escolha afeta a operação ou a evolução do sistema, ela precisa de registro formal.
- **Ct-03 — Mudança que quebra contrato exige MAJOR.** A estabilidade da interface é o que permite a evolução segura.
- **Ct-04 — Referenciar, não copiar.** A duplicação de informação é a raiz da desatualização.
- **Ct-05 — Adequação aos Requisitos.** A escolha de componentes (cache, mensageria, banco) deve ser justificada pelos requisitos funcionais e não funcionais, e não por preferência pessoal.

## 3. Relação com os ADRs

Os ADRs em `03-decisoes/adr/` devem citar explicitamente qual critério (Ct-XX) justifica a decisão tomada. Um ADR que não se encaixa em nenhum critério indica que o critério ainda não foi escrito ou que a decisão não é arquitetural.

## 4. Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | criação do documento | Arquitetura |