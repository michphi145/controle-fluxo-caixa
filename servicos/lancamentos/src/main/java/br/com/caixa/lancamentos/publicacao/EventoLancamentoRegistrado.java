package br.com.caixa.lancamentos.publicacao;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import br.com.caixa.lancamentos.domain.TipoLancamento;

/** Evento v1 de lançamento registrado, conforme o schema da spec 05. */
public record EventoLancamentoRegistrado(
        UUID id,
        int versao,
        UUID lancamentoId,
        Instant registradoEm,
        LocalDate dataReferencia,
        TipoLancamento tipo,
        long valorCentavos) {

    public static final int VERSAO = 1;
}
