# QA4 — Atualização em operação normal

Status: concluído como ensaio (13/12/2026)

## Objetivo

Medir o tempo entre a confirmação de um lançamento (resposta `201`) e a primeira consulta do Saldo que reflete o seu efeito. Meta inicial: p95 de até 5 segundos.

## Resultado

- 30 de 30 amostras com efeito observado.
- p95: 992 ms (meta: até 5000 ms).
- Mínimo e máximo: 475 ms e 996 ms.
- Arquivo: qa4-tempo-de-atualizacao.txt.

## Procedimento

Cada amostra começa só depois que a anterior apareceu no Saldo. Cada uma registra um crédito de R$ 1,00 com data de hoje e consulta o Saldo a cada 100 ms, até 30 segundos. O tempo inclui as consultas, então representa o que um observador enxerga.

## Limitações

- Ensaio local, com uma instância de cada serviço e uma máquina.
- As amostras foram feitas em sequência, sem carga concorrente. O QA4 não mede o comportamento sob pico, que é do QA3.
- 30 amostras dão uma estimativa do p95, não uma medida estatisticamente robusta. A oficial deve usar amostra maior.

## Arquivos

- qa4-tempo-de-atualizacao.txt
