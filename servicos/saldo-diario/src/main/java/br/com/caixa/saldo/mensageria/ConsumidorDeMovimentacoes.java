package br.com.caixa.saldo.mensageria;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import br.com.caixa.saldo.service.MovimentoDiarioService;

/**
 * Consome os eventos de lançamento registrado (spec 03 e spec 05).
 * Qualquer exceção sai do método e é tratada pela política de retentativa do container: três tentativas,
 * com 5 s e 15 s de espera, e depois a DLQ com a mensagem original (mesmo id).
 */
@Component
public class ConsumidorDeMovimentacoes {

    static final int VERSAO_SUPORTADA = 1;

    private final MovimentoDiarioService saldo;

    public ConsumidorDeMovimentacoes(MovimentoDiarioService saldo) {
        this.saldo = saldo;
    }

    @RabbitListener(queues = TopologiaConsumo.FILA)
    public void receber(EventoMovimentacao evento) {
        if (evento.versao() != VERSAO_SUPORTADA) {
            throw new IllegalArgumentException("Versão de contrato não suportada: " + evento.versao());
        }
        saldo.aplicarEvento(evento.id(), evento.dataReferencia(), evento.tipo(), evento.valorCentavos());
    }
}
