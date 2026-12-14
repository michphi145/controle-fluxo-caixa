# Painel de demonstração

Visualização estática que mostra o saldo e os cenários de execução. Ele é uma demonstração e não é fonte de verdade: os dados e as regras ficam nos serviços e nos documentos de `docs/`.

## Como abrir

O painel é servido pela borda Nginx, em `http://127.0.0.1:8081/painel/`, depois que os serviços estiverem de pé. O passo a passo está em [o roteiro de execução local](../docs/05-operacao/02-roteiro-execucao-local.md).

## Como ele recebe os dados

O painel consulta as rotas de negócio pela borda. Ele não guarda senha: a conta de consulta é digitada na página e fica só na memória dela.

## Onde ficam os cenários

Os roteiros de execução dos cenários estão em [o roteiro dos cenários do painel](../docs/05-operacao/03-roteiro-cenarios-painel.md). Os resultados observados estão em [os resultados do painel](../docs/05-operacao/04-resultados-painel.md).
