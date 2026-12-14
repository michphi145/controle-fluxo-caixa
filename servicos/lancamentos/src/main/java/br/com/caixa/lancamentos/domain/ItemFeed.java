package br.com.caixa.lancamentos.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Movimentação entregue ao Saldo diário pelo feed por cursor (spec 02). */
public record ItemFeed(long posicao, UUID eventoId, UUID lancamentoId, TipoLancamento tipo,
        long valorCentavos, LocalDate dataReferencia, Instant registradoEm) {
}
