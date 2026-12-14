# Domínios, complexidade e capacidades

## Contexto

O comerciante precisa acompanhar o caixa do dia. Ele registra entradas e saídas como lançamentos e quer ver, para cada dia, quanto entrou, quanto saiu e qual ficou em caixa. A solução tem dois serviços de negócio.

O serviço de lançamentos guarda o que aconteceu e é a fonte da verdade. O serviço de saldo diário mostra o efeito desses lançamentos, dia a dia. Ele é derivado: se for apagado, pode ser recalculado a partir dos lançamentos.

## Complexidade do case

Para decidir quais conceitos e mecanismos o case justifica, separei a dificuldade essencial, que vem do problema, da dificuldade acidental, que vem das escolhas técnicas. Só a primeira deve guiar o desenho.

O domínio é complicado, no sentido de Cynefin: as regras são conhecidas e bem definidas, e exigem análise cuidadosa, mas não há incerteza sobre o que o negócio quer. As regras são somar créditos e débitos, abrir e fechar o dia, aceitar no máximo um estorno por lançamento e limitar a janela de datas.

A complexidade do domínio é baixa. Não há cálculo financeiro sofisticado, múltiplas moedas nem conciliação.

A complexidade de distribuição é alta. Dois serviços precisam manter o saldo consistente depois de falhas, com entrega ao menos uma vez e reentregas. Essa é a principal fonte de dificuldade.

A complexidade de carga é baixa. São 50 consultas por segundo no pico e um volume modesto de lançamentos. O que pesa é a disponibilidade, não a escala.

A complexidade de correção é alta. Dinheiro exige precisão, trilha de auditoria e resultado idêntico mesmo com reentregas.

Daí saem três partes difíceis, e é a elas que o desenho deve responder:

H1. Manter o saldo consistente entre dois serviços quando um deles cai.

H2. Recalcular a cadeia de saldos quando um lançamento chega com data passada ou quando um estorno é registrado.

H3. Garantir que cada efeito financeiro seja aplicado uma única vez, mesmo com reentregas.

## Princípios arquiteturais

PR1. O registro de lançamentos não depende do saldo diário para confirmar uma gravação. Deriva do RNF1.

PR2. O lançamento é imutável. Correção se faz por compensação, nunca por alteração ou remoção. Deriva do RF4 e do RNF11.

PR3. O saldo é derivado e pode ser recalculado a partir dos lançamentos.

PR4. Nenhum efeito financeiro é aplicado duas vezes. Deriva do RNF6.

PR5. Cada tecnologia precisa se justificar pelo problema que resolve e pelo custo de manter. A alternativa mais simples vence quando o custo não se paga.

PR6. A arquitetura só muda quando um cenário de qualidade deixa de ser cumprido, e não por preferência técnica.

## Stakeholders e preocupações

O comerciante quer que o saldo esteja certo e que o registro nunca fique indisponível. Quer também entender um estorno sem precisar de suporte.

A operação quer detectar falhas cedo, saber o que está atrasado e poder reprocessar sem mexer no banco.

A auditoria quer uma trilha que não pode ser alterada e a capacidade de seguir um lançamento até o saldo que ele afetou.

A equipe de desenvolvimento quer um sistema que consiga manter, com testes que reproduzam os problemas reais.

A banca avaliadora quer ver decisões justificadas e critérios que possam ser verificados.

## Cenários de qualidade

Cada requisito não funcional que traz dificuldade vira um cenário com estímulo, ambiente, resposta e medida. Os cenários também são os critérios que a arquitetura precisa cumprir ao longo do tempo.

QA1. Com o serviço de saldo fora do ar, o registro de lançamentos tem a mesma taxa de sucesso que em operação normal. Medida: nenhuma requisição de registro depende de chamada ao saldo. Deriva do RNF1.

QA2. No pico de 50 consultas por segundo, no máximo 5% das consultas válidas falham por erro ou tempo limite, com p95 de até 300 ms. Deriva do RNF2, do RNF3 e do RNF7.

QA3. Em operação normal, a propagação de um lançamento até o saldo leva no máximo 5 segundos no p95. Deriva do RNF5.

QA4. Reenviar um evento qualquer número de vezes não altera o saldo consolidado. Medida: o saldo após as reentregas é igual ao saldo com uma única entrega. Deriva do RNF6.

QA5. Depois de uma queda, o saldo converge para o recálculo feito a partir dos lançamentos. Medida: divergência zero após a recuperação. Deriva da D1 e do PR3.

## Domínios funcionais e capacidades

O domínio de lançamentos cuida de registrar, consultar e estornar movimentações. Um lançamento é imutável. Quando há erro, lança-se um estorno, que compensa o original. A trilha fica completa.

O domínio de saldo diário cuida de consolidar, apurar, consultar e reconsolidar. O fechamento de um dia é a abertura do seguinte, somada aos créditos e subtraídos os débitos. Quando chega um lançamento com data passada, o dia afetado e os seguintes precisam ser recalculados.

Os domínios de suporte são identidade e acesso, que garante que o comerciante só veja os próprios dados, e observabilidade, que permite acompanhar a saúde dos serviços e rastrear uma requisição até o saldo que ela afetou.

## Modelagem estratégica (DDD)

Uso DDD apenas no nível estratégico. Os subdomínios são Lançamentos e Saldo diário, ambos centrais, e Identidade, que é genérica e pode ser comprada. Observabilidade é infraestrutura, e não um contexto.

Lançamentos é upstream e publica os eventos como linguagem publicada, com versão. Saldo diário é downstream e recebe os eventos por meio de uma camada anticorrupção, que traduz `LancamentoRegistrado` e `LancamentoEstornado` para o modelo próprio do saldo. Assim, uma mudança no formato do evento não se espalha pelo domínio de saldo.

Os dois contextos compartilham apenas o identificador do comerciante. Em Lançamentos, o comerciante é dono da conta. Em Saldo, é a chave de partição da projeção.

Duas decisões de agregado merecem registro. No lançamento, o agregado é o próprio lançamento. O estorno é outro lançamento que referencia o original, e não um filho dele, porque a regra de um estorno por lançamento é garantida por uma restrição de unicidade na mesma transação, e a imutabilidade proíbe alterar o original. No saldo, a raiz do agregado é o comerciante, e não o dia. A abertura de cada dia depende do fechamento do anterior, e a recomposição altera vários dias de uma vez. Com o comerciante como raiz, essa invariante fica dentro de uma única fronteira de consistência.

Não uso o restante da taxonomia tática, como serviços de domínio e repositórios especializados. Eles não resolvem nenhuma das três partes difíceis.

## Eventos

`LancamentoRegistrado` é publicado quando um crédito ou débito é gravado. Carrega o identificador do lançamento, o comerciante, o tipo, o valor em centavos, a moeda, a data do lançamento e o instante do registro.

`LancamentoEstornado` é publicado quando um lançamento é compensado. Carrega o identificador do estorno, o identificador do original, o comerciante, a data do estorno, o valor positivo e o tipo do efeito, que é o contrário do original.

Os dois eventos chegam ao saldo pelo menos uma vez. O consumidor precisa ser idempotente, para que aplicar o mesmo evento duas vezes não mude o saldo.

## Decisões do case

D1. A meta de 5% de falhas vale para as consultas de saldo no pico. Para os eventos, o critério é que os lançamentos confirmados aparecem no saldo depois da recuperação e que as reentregas preservam o valor consolidado.

D2. Um lançamento pode ter data de ontem ou de hoje, ou seja, de D−1 a D, pelo calendário de São Paulo. Datas futuras são rejeitadas.

D3. Cada lançamento original pode receber um único estorno integral. O estorno é registrado na data em que é feito. Ele entra na movimentação do dia e preserva o fechamento do dia original, salvo quando o lançamento e o estorno ocorrem na mesma data. Nesse caso, o fechamento daquela data inclui os dois movimentos. Os fechamentos e aberturas seguintes são recalculados.

A questão Q4, sobre a retenção do histórico, continua em aberto no documento 02.
