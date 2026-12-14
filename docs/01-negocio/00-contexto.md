# Contexto do Sistema — Controle de Caixa

**Descrição:** Define a fronteira, os atores e as restrições externas do sistema de controle de caixa.

Owner: Arquitetura
Status: vigente
Revisado em: 10/12/2026

## 1. Propósito do Sistema

Um comerciante precisa controlar o seu fluxo de caixa diário com lançamentos (débitos e créditos) e obter um relatório de saldo diário consolidado. O sistema deve garantir que o registro de lançamentos continue funcionando mesmo se o serviço de consolidação falhar.

## 2. Fronteira (Dentro / Fora)

- **Dentro do escopo:** Registro de lançamentos, consulta de lançamentos, cálculo do saldo diário consolidado e disponibilização do relatório (consulta e exportação para CSV/Excel).
- **Fora do escopo:** Emissão de notas fiscais, controle de estoque e cadastro de clientes.

*Nota: O case não exige integração com sistemas externos nem fluxo de aprovação de ajustes. O foco é o controle de caixa e a visualização do saldo consolidado.*

## 3. Atores e Sistemas Externos

| Ator / Sistema | Tipo | Interação | Restrição imposta |
|---|---|---|---|
| Comerciante | Humano | Registra lançamentos, consulta o saldo diário e exporta o relatório. | Precisa de interface simples e permissão total sobre seu próprio caixa. |

*Nota: O case cita apenas o comerciante como ator humano. O serviço de consolidado diário é um componente interno da solução, não um sistema externo.*

## 4. Restrições Externas (de Negócio)

- **Continuidade do Caixa:** O serviço de lançamentos precisa continuar operando mesmo que o serviço de consolidado fique indisponível. O comerciante não pode parar de registrar o movimento do caixa.
- **Volume de Acesso:** Em dias de picos, o serviço de consolidado diário recebe 50 requisições por segundo, com no máximo 5% de perda de requisições.
- **Segurança Básica:** O sistema deve garantir autenticação (para que o caixa do comerciante não seja acessado por terceiros) e rastreabilidade dos lançamentos.

## 5. Cenário Atual (AS-IS)

O case não detalha a solução atual do comerciante. No entanto, a necessidade de um sistema que controle lançamentos e consolide o saldo diário indica uma **lacuna no cenário atual**: o comerciante não dispõe de uma solução que atenda plenamente a esses requisitos de controle e consolidação.

*(Nota: O case não especifica se o controle atual é feito por planilhas, cadernos, sistemas legados ou se é inexistente. O AS-IS foca na lacuna que a nova solução deve preencher).*

## 6. Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | criação do documento | Arquitetura |