package br.com.caixa.lancamentos.publicacao;

import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;

/**
 * Publica com confirmação do broker e com a flag mandatory. Só retorna com sucesso quando o broker
 * confirma e a mensagem é roteada para uma fila. O identificador da mensagem é o ID do evento.
 */
public class RabbitPublicadorDeEventos implements PublicadorDeEventos {

    private final RabbitTemplate template;
    private final String exchange;
    private final String routingKey;
    private final Duration tempoConfirmacao;

    public RabbitPublicadorDeEventos(RabbitTemplate template, String exchange, String routingKey,
            Duration tempoConfirmacao) {
        this.template = template;
        this.exchange = exchange;
        this.routingKey = routingKey;
        this.tempoConfirmacao = tempoConfirmacao;
    }

    @Override
    public void publicar(EventoLancamentoRegistrado evento) {
        CorrelationData correlacao = new CorrelationData(evento.id().toString());
        try {
            template.convertAndSend(exchange, routingKey, evento, mensagem -> {
                mensagem.getMessageProperties().setMessageId(evento.id().toString());
                return mensagem;
            }, correlacao);
            CorrelationData.Confirm confirmacao = correlacao.getFuture()
                    .get(tempoConfirmacao.toMillis(), TimeUnit.MILLISECONDS);
            if (!confirmacao.isAck()) {
                throw new FalhaDePublicacaoException(
                        "Broker recusou a mensagem: " + confirmacao.getReason(), false, null);
            }
            var devolvida = correlacao.getReturned();
            if (devolvida != null) {
                throw new FalhaDePublicacaoException(
                        "Mensagem sem rota para " + devolvida.getRoutingKey() + ": " + devolvida.getReplyText(),
                        false, null);
            }
        } catch (AmqpException | TimeoutException | ExecutionException e) {
            throw new FalhaDePublicacaoException("Broker indisponível ou sem confirmação: " + e.getMessage(),
                    true, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FalhaDePublicacaoException("Publicação interrompida", true, e);
        }
    }
}
