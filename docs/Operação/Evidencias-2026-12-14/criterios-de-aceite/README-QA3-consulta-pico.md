# QA3 — Consulta no pico, rodada oficial (preliminar, local)

Status: concluído como medição preliminar, em máquina local (rodada oficial, 14/12/2026). A medição oficial será feita na infraestrutura de nuvem do MVP2.

## Objetivo

Verificar a carga de consulta do saldo diário no pico: 50 requisições por segundo durante 300 segundos, com o líquido esperado do dia.

## Resultado

- k6 v2.4.0, execução local, de 5 minutos (QA3-00-versao-k6.txt).
- Líquido esperado da carga, lido no início: informado em QA3-00-liquido-esperado.txt.
- Consultas corretas no prazo: 99,59% (14905 de 14966). Limiar: 95%. Atendido.
- Latência das consultas bem-sucedidas: p95 de 98,23 ms. Limiar: menos de 300 ms. Atendido.
- Falhas de requisição: 58 de 14966 (0,38%). Não investigadas nesta rodada.
- Iterações descartadas pelo k6: 35 (não conseguiram ser disparadas no ritmo). Detalhes em QA3-01-saida-k6.txt.

## Limitações

- Medição local, com os containers e o k6 na mesma máquina. Não é a medição oficial do QA3.
- As falhas de requisição e as iterações descartadas aparecem nos números e não foram explicadas nesta rodada. Hipóteses já registradas no ensaio: pausa da máquina, coleta de lixo da JVM e pressão de memória do Docker Desktop.
- Durante a carga, nenhum lançamento foi registrado para o dia 14/12/2026, para o líquido ficar estável.

## Arquivos

- QA3-00-versao-k6.txt
- QA3-00-liquido-esperado.txt
- QA3-01-saida-k6.txt
- QA3-02-resumo-k6.json
