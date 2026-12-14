# QA4 — Atualização em operação normal, rodada oficial

Status: concluído (rodada oficial, 14/12/2026).

## Objetivo

Medir o tempo entre a confirmação de um lançamento (resposta `201`) e a primeira consulta do Saldo que reflete o seu efeito. Meta: p95 de até 5 segundos.

## Resultado

- 50 de 50 amostras com efeito observado (QA4-01-amostras.txt).
- p95: 1000 ms (meta: até 5000 ms).
- Mínimo: 503 ms. Máximo: 2174 ms.
- Resumo: QA4-02-resumo.txt.

## Procedimento

Cada amostra começa só depois que a anterior apareceu no Saldo. Cada uma registra um crédito de R$ 1,00 com data de hoje (14/12/2026) e consulta o Saldo a cada 100 ms, até 30 segundos. O tempo é medido a partir da resposta `201`, e inclui as consultas, então representa o que um observador enxerga.

## Limitações

- Execução local, com uma instância de cada serviço e uma máquina.
- As amostras foram feitas em sequência, sem carga concorrente. O comportamento sob pico é o QA3.
- O ensaio prévio usou 30 amostras. Esta rodada usou 50, como o próprio critério pede para a oficial. Os números do ensaio não foram reaproveitados.
- Os 50 créditos de R$ 1,00 entram no movimento de 14/12/2026, somando R$ 50,00 ao líquido do dia.

## Arquivos

- QA4-01-amostras.txt
- QA4-02-resumo.txt
