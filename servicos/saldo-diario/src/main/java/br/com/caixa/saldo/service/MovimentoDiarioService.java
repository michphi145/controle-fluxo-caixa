package br.com.caixa.saldo.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.caixa.saldo.domain.MovimentoDia;
import br.com.caixa.saldo.domain.PeriodoInvalidoException;
import br.com.caixa.saldo.domain.Sentido;
import br.com.caixa.saldo.repository.ProjecaoRepository;

/** Aplica os eventos da fila à projeção e responde a consulta por data e por intervalo (spec 03). */
@Service
public class MovimentoDiarioService {

    static final int MAXIMO_DIAS = 366;

    private final ProjecaoRepository projecao;
    private final FalhaInjetada falhas;

    public MovimentoDiarioService(ProjecaoRepository projecao, FalhaInjetada falhas) {
        this.projecao = projecao;
        this.falhas = falhas;
    }

    /**
     * Efeito e registro em eventos_processados numa única transação (spec 03, M8 e M9).
     * Se algo falha antes do commit, nada é aplicado e a mensagem não é confirmada.
     */
    @Transactional
    public void aplicarEvento(UUID eventoId, LocalDate dataReferencia, String tipo, long valorCentavos) {
        Sentido sentido = Sentido.de(tipo);
        long creditos = sentido == Sentido.CREDITO ? valorCentavos : 0L;
        long debitos = sentido == Sentido.DEBITO ? valorCentavos : 0L;
        if (falhas.atinge(eventoId)) {
            throw new IllegalStateException("Falha injetada para o evento " + eventoId);
        }
        if (projecao.registrarEvento(eventoId) == 1) {
            projecao.somarMovimento(dataReferencia, creditos, debitos);
        }
    }

    @Transactional(readOnly = true)
    public MovimentoDia dia(LocalDate data) {
        return intervalo(data, data).get(0);
    }

    /** Um item por data, em ordem crescente, incluindo datas sem movimento (RF7 e RF12). */
    @Transactional(readOnly = true)
    public List<MovimentoDia> intervalo(LocalDate inicio, LocalDate fim) {
        if (inicio.isAfter(fim)) {
            throw new PeriodoInvalidoException("O início não pode ser posterior ao fim.");
        }
        if (ChronoUnit.DAYS.between(inicio, fim) + 1 > MAXIMO_DIAS) {
            throw new PeriodoInvalidoException("O intervalo não pode passar de " + MAXIMO_DIAS + " dias.");
        }
        Map<LocalDate, MovimentoDia> porData = new HashMap<>();
        for (MovimentoDia movimento : projecao.movimentos(inicio, fim)) {
            porData.put(movimento.data(), movimento);
        }
        List<MovimentoDia> resultado = new ArrayList<>();
        for (LocalDate data = inicio; !data.isAfter(fim); data = data.plusDays(1)) {
            resultado.add(porData.getOrDefault(data, MovimentoDia.zero(data)));
        }
        return resultado;
    }
}
