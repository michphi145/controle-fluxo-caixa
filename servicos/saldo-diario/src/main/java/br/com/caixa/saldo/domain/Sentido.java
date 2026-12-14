package br.com.caixa.saldo.domain;

public enum Sentido {
    CREDITO,
    DEBITO;

    /** Traduz o tipo do contrato (spec 05). Tipo desconhecido é recusado, não ignorado (spec 03). */
    public static Sentido de(String tipo) {
        return switch (tipo) {
            case "CREDITO" -> CREDITO;
            case "DEBITO" -> DEBITO;
            default -> throw new IllegalArgumentException("Tipo de movimentação não suportado: " + tipo);
        };
    }
}
