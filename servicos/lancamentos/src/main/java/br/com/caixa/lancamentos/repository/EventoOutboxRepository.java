package br.com.caixa.lancamentos.repository;

import java.sql.Timestamp;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import br.com.caixa.lancamentos.domain.EventoOutbox;

@Repository
public class EventoOutboxRepository {

    private final JdbcTemplate jdbc;

    public EventoOutboxRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void inserir(EventoOutbox evento) {
        jdbc.update("INSERT INTO evento_outbox (id, lancamento_id, criado_em) VALUES (?, ?, ?)",
                evento.id(),
                evento.lancamentoId(),
                Timestamp.from(evento.criadoEm()));
    }
}
