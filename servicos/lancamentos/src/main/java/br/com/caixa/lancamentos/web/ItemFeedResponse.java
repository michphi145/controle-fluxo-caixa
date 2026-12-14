package br.com.caixa.lancamentos.web;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import br.com.caixa.lancamentos.domain.ItemFeed;
import br.com.caixa.lancamentos.domain.TipoLancamento;

public record ItemFeedResponse(long posicao, UUID eventoId, UUID lancamentoId, TipoLancamento tipo,
        long valorCentavos, LocalDate dataReferencia, Instant registradoEm) {

    public static ItemFeedResponse de(ItemFeed item) {
        return new ItemFeedResponse(item.posicao(), item.eventoId(), item.lancamentoId(), item.tipo(),
                item.valorCentavos(), item.dataReferencia(), item.registradoEm());
    }
}
