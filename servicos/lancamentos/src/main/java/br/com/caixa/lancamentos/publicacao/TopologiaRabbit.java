package br.com.caixa.lancamentos.publicacao;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Topologia do RabbitMQ compartilhada por publicador e consumidor (ADR2, spec 05). */
@Configuration
public class TopologiaRabbit {

    public static final String EXCHANGE = "caixa.movimentacoes";
    public static final String ROUTING_KEY = "lancamento.registrado";
    public static final String FILA = "consolidacao.movimentacoes";

    @Bean
    TopicExchange exchangeMovimentacoes() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    Queue filaMovimentacoes() {
        // Argumentos idênticos aos do consumidor do Saldo diário. O broker recusa declarações divergentes.
        return QueueBuilder.durable(FILA)
                .withArgument("x-dead-letter-exchange", "caixa.movimentacoes.falhas")
                .withArgument("x-dead-letter-routing-key", "consolidacao.movimentacoes.falhas")
                .build();
    }

    @Bean
    Binding ligacaoMovimentacoes(Queue filaMovimentacoes, TopicExchange exchangeMovimentacoes) {
        return BindingBuilder.bind(filaMovimentacoes).to(exchangeMovimentacoes).with(ROUTING_KEY);
    }

    @Bean
    MessageConverter conversorJson() {
        return new Jackson2JsonMessageConverter();
    }
}
