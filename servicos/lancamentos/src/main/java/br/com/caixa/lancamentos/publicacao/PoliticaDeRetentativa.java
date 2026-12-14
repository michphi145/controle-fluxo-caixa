package br.com.caixa.lancamentos.publicacao;

import java.time.Duration;

/**
 * Espera progressiva entre tentativas de publicação: 5 s, 15 s, 45 s, até o teto.
 * O consumidor usa a mesma cadência inicial (spec 05).
 */
public class PoliticaDeRetentativa {

    private static final int FATOR = 3;

    private final Duration inicial;
    private final Duration maxima;

    public PoliticaDeRetentativa(Duration inicial, Duration maxima) {
        this.inicial = inicial;
        this.maxima = maxima;
    }

    /** falhas: número total de falhas do evento, incluindo a que acabou de acontecer (>= 1). */
    public Duration esperaApos(int falhas) {
        long espera = inicial.toMillis();
        for (int i = 1; i < falhas && espera < maxima.toMillis(); i++) {
            espera *= FATOR;
        }
        return Duration.ofMillis(Math.min(espera, maxima.toMillis()));
    }
}
