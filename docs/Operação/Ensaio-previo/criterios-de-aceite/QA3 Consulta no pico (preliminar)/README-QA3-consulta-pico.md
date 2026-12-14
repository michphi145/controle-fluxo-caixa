# QA3 — Consulta no pico (preliminar)

Status: concluído como preliminar (ensaio prévio, 13/12/2026)

## Objetivo

Ensaiar a carga de consulta do saldo diário no pico: 50 requisições por segundo durante 300 segundos, com o líquido esperado de 7500 centavos.

## Resultado

- k6 v2.4.0, execução local, sem interrupções: 15001 iterações, código de saída 0.
- Requisições sem falha dentro de 2 s: 14967 de 15001 (99,77%), conforme `http_req_failed` do `resumo-k6.json`. Limiar: 95%. Atendido.
- Latência das consultas bem-sucedidas: p95 de 111,68 ms. Limiar: menos de 300 ms. Atendido.
- Falhas de requisição: 34 de 15001 (0,23%). Todas são timeouts do cliente, de 2 s, concentradas em um mesmo segundo, por volta de 27 s após o início. Nenhum erro foi registrado no log do Saldo nesse período.

## Limitações

- A causa dos 34 timeouts não está confirmada. Hipóteses a investigar: pausa da máquina local, coleta de lixo da JVM ou pressão de memória do Docker Desktop (cerca de 2,9 GB).
- Esta é uma medição preliminar, em máquina local, com os containers na mesma máquina do k6. Não é a medição oficial do QA3.
- A medição oficial será feita na infraestrutura de nuvem do MVP2.

## Arquivos

- 00-versao-k6.txt
- saida-k6.txt
- resumo-k6.json
