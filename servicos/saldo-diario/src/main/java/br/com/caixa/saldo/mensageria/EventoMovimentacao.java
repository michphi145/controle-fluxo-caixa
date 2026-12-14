package br.com.caixa.saldo.mensageria;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Leitura do evento de lançamento registrado (spec 05). O tipo chega como texto, e a tradução para o modelo
 * do Saldo diário é feita no domínio, que recusa tipos desconhecidos.
 */
public record EventoMovimentacao(
        UUID id,
        int versao,
        UUID lancamentoId,
        Instant registradoEm,
        LocalDate dataReferencia,
        String tipo,
        long valorCentavos) {
}
