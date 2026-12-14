package br.com.caixa.lancamentos.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record Lancamento(
        UUID id,
        TipoLancamento tipo,
        String descricao,
        long valorCentavos,
        LocalDate dataReferencia,
        Instant registradoEm,
        String registradoPor) {
}
