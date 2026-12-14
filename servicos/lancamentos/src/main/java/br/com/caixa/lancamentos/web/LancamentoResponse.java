package br.com.caixa.lancamentos.web;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import br.com.caixa.lancamentos.domain.Lancamento;
import br.com.caixa.lancamentos.domain.TipoLancamento;

public record LancamentoResponse(
        UUID id,
        TipoLancamento tipo,
        String descricao,
        long valorCentavos,
        LocalDate dataReferencia,
        Instant registradoEm,
        String registradoPor) {

    public static LancamentoResponse de(Lancamento lancamento) {
        return new LancamentoResponse(lancamento.id(), lancamento.tipo(), lancamento.descricao(),
                lancamento.valorCentavos(), lancamento.dataReferencia(), lancamento.registradoEm(),
                lancamento.registradoPor());
    }
}
