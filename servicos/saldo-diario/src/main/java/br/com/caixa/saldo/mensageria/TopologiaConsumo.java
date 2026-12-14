package br.com.caixa.saldo.mensageria;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topologia do consumidor do Saldo diário (spec 05). Os argumentos da fila principal precisam ser
 * idênticos aos declarados pelo publicador de Lançamentos, senão o broker recusa a declaração.
 */
@Configuration
public class TopologiaConsumo {

    public static final String EXCHANGE = "caixa.movimentacoes";
    public static final String ROUTING_KEY = "lancamento.registrado";
    public static final String FILA = "consolidacao.movimentacoes";
    public static final String EXCHANGE_FALHAS = "caixa.movimentacoes.falhas";
    public static final String FILA_FALHAS = "consolidacao.movimentacoes.falhas";

    @Bean
    TopicExchange exchangeMovimentacoes() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    DirectExchange exchangeFalhas() {
        return new DirectExchange(EXCHANGE_FALHAS, true, false);
    }

    @Bean
    Queue filaMovimentacoes() {
        return QueueBuilder.durable(FILA)
                .withArgument("x-dead-letter-exchange", EXCHANGE_FALHAS)
                .withArgument("x-dead-letter-routing-key", FILA_FALHAS)
                .build();
    }

    @Bean
    Queue filaFalhas() {
        return new Queue(FILA_FALHAS, true);
    }

    @Bean
    Binding ligacaoMovimentacoes(Queue filaMovimentacoes, TopicExchange exchangeMovimentacoes) {
        return BindingBuilder.bind(filaMovimentacoes).to(exchangeMovimentacoes).with(ROUTING_KEY);
    }

    @Bean
    Binding ligacaoFalhas(Queue filaFalhas, DirectExchange exchangeFalhas) {
        return BindingBuilder.bind(filaFalhas).to(exchangeFalhas).with(FILA_FALHAS);
    }

    @Bean
    MessageConverter conversorJson() {
        return new Jackson2JsonMessageConverter();
    }
}
