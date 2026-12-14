package br.com.caixa.lancamentos.publicacao;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import br.com.caixa.lancamentos.domain.TipoLancamento;

/** Evento da outbox ainda sem publicado_em. O registradoEm vem de criado_em, o mesmo instante do lançamento. */
public record EventoPendente(
        UUID id,
        UUID lancamentoId,
        Instant registradoEm,
        LocalDate dataReferencia,
        TipoLancamento tipo,
        long valorCentavos,
        int tentativas) {

    public EventoLancamentoRegistrado paraEvento() {
        return new EventoLancamentoRegistrado(id, EventoLancamentoRegistrado.VERSAO, lancamentoId,
                registradoEm, dataReferencia, tipo, valorCentavos);
    }
}
