package br.com.caixa.saldo.web;

import java.time.LocalDate;

import br.com.caixa.saldo.domain.MovimentoDia;

/** Formato do contrato em specs/03-saldo-diario/openapi.yaml (MovimentoDiario). */
public record MovimentoDiarioResponse(
        LocalDate data,
        long creditosCentavos,
        long debitosCentavos,
        long movimentoLiquidoCentavos) {

    public static MovimentoDiarioResponse de(MovimentoDia dia) {
        return new MovimentoDiarioResponse(dia.data(), dia.creditosCentavos(), dia.debitosCentavos(),
                dia.movimentoLiquidoCentavos());
    }
}
