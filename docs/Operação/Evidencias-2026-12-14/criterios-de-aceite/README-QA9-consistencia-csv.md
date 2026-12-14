# QA9 — Consistência do CSV, rodada oficial

Status: concluído (rodada oficial, 14/12/2026).

## Objetivo

Verificar que o CSV exportado por Lançamentos é consistente com o movimento diário do Saldo: os totais batem com a soma dos detalhes, os dias sem movimento aparecem zerados e o período sem registros tem uma linha consolidada por dia.

## Resultado

- Período exportado: 10/12/2026 a 14/12/2026, com 5 dias (QA9-02-conferencia.txt).
- Linhas consolidadas no CSV: 5, uma por dia, incluindo os dias sem movimento (10/12, 11/12 e 12/12), que aparecem com zero.
- Em todos os 5 dias, os créditos, os débitos e o líquido do CSV batem com o Saldo e com a soma dos detalhes do mesmo dia.
- Exemplos de conferência: 13/12 com crédito de 10000 e líquido de 10000; 14/12 com crédito de 2500, débito de 7000 e líquido de -4500.

## Arquivos

- QA9-01-exportacao.csv
- QA9-02-conferencia.txt

## Limitações

- A regra de separador e de escape do CSV é coberta pelos testes automatizados de `ExportacaoCsvTest`. Esta evidência prova a consistência dos totais no período, não o escape de campos com ponto e vírgula.
