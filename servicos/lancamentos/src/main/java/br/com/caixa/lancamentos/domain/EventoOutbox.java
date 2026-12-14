package br.com.caixa.lancamentos.domain;

import java.time.Instant;
import java.util.UUID;

public record EventoOutbox(UUID id, UUID lancamentoId, Instant criadoEm) {
}
