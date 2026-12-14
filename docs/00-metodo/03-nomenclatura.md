# Nomenclatura — Controle de Caixa

**Descrição:** Define as regras de nomenclatura para pastas, arquivos, IDs, status e formatos de data do projeto.

Owner: Arquitetura
Status: vigente
Revisado em: 10/12/2026

Regras de nome para arquivos, IDs, pastas e status. Termos e siglas ficam no 04-glossario.md; este documento diz como nomear, não o que o termo significa.

## 1. Pastas

- Numeração com dois dígitos: 01-, 02-, ...
- Nome em minúsculas, sem acento, com hífen: 01-negocio, 03-decisoes, 05-operacao.
- Subpastas de artefato repetível usam plural e o nome do artefato: adr/, building-blocks/, evidencias/.
- Subpastas de archive guardam artefatos substituídos ou obsoletos: adr/archive/, building-blocks/archive/.

## 2. Arquivos de documento

Padrão: NN-slug.md
- **NN**: ordem dentro da pasta (00, 01, 02...).
- **slug**: nome curto em minúsculas, hífen, sem acento.

Exemplos:
- 00-contexto.md
- 01-capacidades.md
- 02-plano-de-transicao.md
- 03-governanca-documentos.md

## 3. Arquivos de artefato repetível

### ADR
`ADR-NNN-slug.md`
- **NNN**: sequencial de três dígitos, nunca reutilizado.
- **slug**: título curto da decisão.

Exemplo: `ADR-001-separar-abb-sbb.md`
ADR substituído ou obsoleto é movido para `adr/archive/`, mantendo o nome.

### Building Block
`BB-XX-slug.md`
- **XX**: identificador do Building Block (01, 02, ...).
- **slug**: nome da capacidade garantida.

Exemplo: `BB-01-autenticacao.md`
Building Block obsoleto é movido para `building-blocks/archive/`, mantendo o nome.

### Evidência
Estrutura: `evidencias/YYYY/MM/YYYY-MM-DD-tipo.md`
Exemplo: `evidencias/2026/12/2026-12-10-testes.md`

Regras:
- A data ISO completa fica no nome do arquivo, mesmo com ano e mês na pasta. O nome é autoexplicativo fora da pasta.
- A pasta do mês é criada na primeira evidência do mês. Não pré-criar pastas de meses futuros.
- **tipo**: testes, carga, execucao, validacao.

## 4. IDs internos

| ID | Representa |
|---|---|
| `Cs-01` | Capacidade de negócio |
| `Csn-01` | Capacidade de suporte (transversal) |
| `Dm1` | Domínio |
| `Sub1` | Subdomínio (dentro do domínio) |
| `Sub1.1` | Sub-subdomínio (hierarquia) |
| `RF-01` | Requisito Funcional |
| `RNF-01` | Requisito Não Funcional |
| `BB-01` | Building Block |
| `ADR-001` | Architecture Decision Record |

Regras de ID:
- ID é único, estável e nunca reutilizado.
- ID não carrega significado além do tipo.
- A hierarquia de domínio segue a lógica: `Dm1` → `Sub1` → `Sub1.1`.

## 5. Status

- `vigente`: artefato vale hoje.
- `obsoleto`: substituído ou fora de uso; aponta substituto; vai para archive/.
- `proposto`: só Building Block e ADR, antes de aprovação.
- `rejeitado`: só ADR, alternativa descartada.
- `adiado`: só ADR, decisão postergada com Condição de revisão.
- `substituído por ADR-NNN`: só ADR; vai para archive/.

Não usar: vivo, ativo, atual, em uso, rascunho. "Em uso" é valor do campo Aplicação, não status.

## 6. Campos de ADR

- **Aplicação:** `em uso` | `não iniciada` | `encerrada`.
- **Condição de revisão:** condição verificável ou data ISO (obrigatório quando Status = adiado).

## 7. Datas

- No texto: `10/12/2026`.
- Em nome de arquivo de evidência: `2026-12-10` (ISO).
- Em campo de ordenação: `2026-12-10` (ISO).

Se a ordenação depende da data, use ISO em algum campo.

## 8. Versão de contrato

`MAJOR.MINOR.PATCH`
- **MAJOR:** quebra contrato (v1 → v2).
- **MINOR:** aditivo compatível (v1.0 → v1.1).
- **PATCH:** interno, não observável (v1.0.0 → v1.0.1).

O `info.version` do `openapi.yaml` segue o contrato do ABB, não a implementação.

## 9. Regras de consistência

- Um nome, um artefato. Não usar dois nomes para a mesma coisa.
- Slug em português, sem acento, sem espaço.
- Prefixo de tipo (ADR-, BB-) só em artefato repetível.
- Se renomear, faça em lote e registre no histórico do documento.
- O nome da pasta segue o nome do artefato: "Building Block" → `building-blocks/`.
- Transição para obsoleto move o arquivo para `archive/`.

## 10. Histórico de revisão

| Data | O que mudou | Revisor |
|---|---|---|
| 10/12/2026 | criação do documento | Arquitetura |