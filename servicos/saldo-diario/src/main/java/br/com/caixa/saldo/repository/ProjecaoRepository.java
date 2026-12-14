package br.com.caixa.saldo.repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import br.com.caixa.saldo.domain.MovimentoDia;

@Repository
public class ProjecaoRepository {

    private final JdbcTemplate jdbc;

    public ProjecaoRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Devolve 1 quando o evento é novo e 0 quando já foi processado (efeito único, RNF6). */
    public int registrarEvento(UUID eventoId) {
        return jdbc.update(
                "INSERT INTO eventos_processados (evento_id) VALUES (?) ON CONFLICT (evento_id) DO NOTHING",
                eventoId);
    }

    public void somarMovimento(LocalDate data, long creditos, long debitos) {
        jdbc.update("""
                INSERT INTO projecao_diaria (data, creditos_centavos, debitos_centavos)
                VALUES (?, ?, ?)
                ON CONFLICT (data) DO UPDATE SET
                    creditos_centavos = projecao_diaria.creditos_centavos + EXCLUDED.creditos_centavos,
                    debitos_centavos  = projecao_diaria.debitos_centavos + EXCLUDED.debitos_centavos
                """, Date.valueOf(data), creditos, debitos);
    }

    public List<MovimentoDia> movimentos(LocalDate inicio, LocalDate fim) {
        return jdbc.query("""
                SELECT data, creditos_centavos, debitos_centavos
                FROM projecao_diaria WHERE data BETWEEN ? AND ? ORDER BY data
                """,
                (rs, numeroLinha) -> new MovimentoDia(
                        rs.getDate("data").toLocalDate(),
                        rs.getLong("creditos_centavos"),
                        rs.getLong("debitos_centavos")),
                Date.valueOf(inicio), Date.valueOf(fim));
    }
}
