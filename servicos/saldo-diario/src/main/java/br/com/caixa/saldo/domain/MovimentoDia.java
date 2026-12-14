package br.com.caixa.saldo.domain;

import java.time.LocalDate;

/** Movimento de uma data (spec 03). O movimento líquido é calculado na leitura, não guardado (RN4). */
public record MovimentoDia(LocalDate data, long creditosCentavos, long debitosCentavos) {

    public static MovimentoDia zero(LocalDate data) {
        return new MovimentoDia(data, 0L, 0L);
    }

    public long movimentoLiquidoCentavos() {
        return creditosCentavos - debitosCentavos;
    }
}
