package br.com.caixa.lancamentos.publicacao;

import java.time.Duration;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Ligação do publicador ao RabbitMQ. Existe só no perfil publicador (processo separado, ADR2). */
@Configuration
@Profile("publicador")
public class ConfiguracaoPublicador {

    @Bean
    PoliticaDeRetentativa politicaDeRetentativa(
            @Value("${caixa.publicador.espera-inicial-ms:5000}") long esperaInicialMs,
            @Value("${caixa.publicador.espera-maxima-ms:300000}") long esperaMaximaMs) {
        return new PoliticaDeRetentativa(Duration.ofMillis(esperaInicialMs), Duration.ofMillis(esperaMaximaMs));
    }

    @Bean
    PublicadorDeEventos publicadorDeEventos(RabbitTemplate template,
            @Value("${caixa.publicador.tempo-confirmacao-ms:5000}") long tempoConfirmacaoMs) {
        return new RabbitPublicadorDeEventos(template, TopologiaRabbit.EXCHANGE, TopologiaRabbit.ROUTING_KEY,
                Duration.ofMillis(tempoConfirmacaoMs));
    }
}
