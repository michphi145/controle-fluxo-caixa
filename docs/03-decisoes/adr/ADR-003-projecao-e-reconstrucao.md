# ADR-003. Projeção de consulta e reconstrução

> **Status:** proposto. Ver [índice de decisões](../INDICE.md).
> **Aplicação:** não iniciada (reconstrução; a projeção de leitura do MVP1 está em uso, BB-04).
> **Critérios:** Ct-02, Ct-05.
> **Relaciona-se com:** ADR-001, ADR-002 e QA2.

## Contexto

O saldo diário precisa ser consultado de forma rápida e consistente. A projeção de leitura é alimentada pelos eventos de lançamento. A reconstrução da projeção, a partir do histórico oficial, é uma necessidade de recuperação.

## Decisão

- **MVP1:** Adotar a **projeção de leitura por data**, consultada pelo movimento diário. A projeção é alimentada pelos eventos do RabbitMQ.
- **Reconstrução:** Fica para uma etapa posterior, fora do MVP1. O desenho do ponto de corte é uma proposta (ver abaixo).

## Desenho da reconstrução (proposta)

O Saldo diário pausa a aplicação de novas movimentações e aguarda o término da atualização em andamento. Depois, obtém de Lançamentos os registros oficiais e o ponto de corte do **mesmo recorte consistente**. Se a leitura for paginada, todas as páginas usam o mesmo recorte.

A recomposição ocorre em uma projeção separada. Enquanto isso, a consulta usa a **última projeção consistente**, que pode ficar defasada. A projeção reconstruída é ativada após a conclusão, e o consumo retoma pelos **eventos posteriores ao corte**.

O prazo de **60 segundos por leitura** e o limite de **três tentativas por execução** são suposições adotadas para o teste. Se a leitura exceder o prazo ou for interrompida, a projeção incompleta é descartada e a próxima tentativa obtém um novo recorte. Ao esgotar as tentativas, a execução termina como **Falha** e a última projeção consistente permanece ativa.

### Acionamento e registro

No MVP local, a **equipe de operação** usa o comando documentado no README. O comando registra a solicitação com a **conta operacional** usada. O banco admite **uma reconstrução ativa por vez**.

| Tabela | Registro |
|---|---|
| `execucoes_reconstrucao` | Identificador, estado, horário de solicitação, horário de encerramento e conta operacional. Estados: **Solicitada**, **Em execução**, **Concluída** e **Falha**. |
| `tentativas_reconstrucao` | Identificador da execução, número da tentativa, início e fim da tentativa, início e fim da leitura e ponto de corte. Resultados: **Concluída**, **Prazo de leitura excedido** e **Falha**. |

## Questão em aberto (para o incremento de reconstrução)

**Status:** aberta, fora do MVP1.

Avaliar duas opções:
1. **Suspender a aplicação** e aguardar as transações em curso. A pausa vale só para a aplicação dos eventos. Lançamentos continua registrando, e a consulta mantém a projeção anterior até a troca.
2. **Construir a nova projeção em paralelo**, incorporar os eventos posteriores ao recorte e coordenar a troca.

Em ambas, a ativação deve preservar a correspondência entre os valores apurados e os IDs incorporados. Ler os IDs aplicados no momento da troca, por si só, é insuficiente: um evento aplicado só na projeção antiga, depois do recorte, teria o ID copiado para a nova geração sem o efeito correspondente. O consumidor o reconheceria como duplicata, e o valor ficaria incorreto. A projeção nova e seu conjunto de IDs precisam representar as mesmas movimentações.

**Encaminhamento:** começar pela opção 1, por ter menos estados concorrentes para validar. Só evoluir para a opção 2 se a duração medida da pausa comprometer a meta de atualização.

**Teste previsto:** cobrir um evento aplicado na projeção antiga durante a reconstrução e uma reentrega após a troca. O resultado precisa mostrar que o valor e o conjunto de IDs continuam correspondentes.

## Consequências

- O MVP1 entrega a projeção de leitura sem a reconstrução.
- A reconstrução é uma evolução posterior, com incremento próprio.
- O QA2 (recuperação) cobre a retomada e a reentrega no MVP1; a reconstrução fica pendente.

## Histórico

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | Criação do documento | Arquitetura |
| 12/12/2026 | Reconstrução separada do MVP1. Questão em aberto registrada com explicação e teste previsto. | Arquitetura |
| 14/12/2026 | Status ajustado para proposto, com aplicação não iniciada para a reconstrução, e critérios Ct citados. | Arquitetura |
| 14/12/2026 | Arquivo renomeado conforme a nomenclatura. Cabeçalho, status e referências atualizados. | Arquitetura |
