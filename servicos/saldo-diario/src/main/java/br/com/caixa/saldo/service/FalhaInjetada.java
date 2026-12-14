package br.com.caixa.saldo.service;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Component;

import br.com.caixa.saldo.config.PropriedadesSaldo;

/**
 * Falha injetada para o cenário 9 (spec 03, S9): o consumidor recusa o evento indicado antes de alterar a projeção.
 * Vazia em operação normal. Usada apenas em teste e no roteiro de demonstração.
 */
@Component
public class FalhaInjetada {

    private final AtomicReference<UUID> evento = new AtomicReference<>();

    public FalhaInjetada(PropriedadesSaldo propriedades) {
        this.evento.set(propriedades.falhaEventoId());
    }

    public void definir(UUID eventoId) {
        evento.set(eventoId);
    }

    public boolean atinge(UUID eventoId) {
        UUID alvo = evento.get();
        return alvo != null && alvo.equals(eventoId);
    }
}
