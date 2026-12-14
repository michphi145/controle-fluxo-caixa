package br.com.caixa.lancamentos.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import br.com.caixa.lancamentos.domain.ItemFeed;
import br.com.caixa.lancamentos.domain.TipoLancamento;

@Repository
public class FeedRepository {

    private final JdbcTemplate jdbc;

    public FeedRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Reserva a próxima posição. Deve ser chamado dentro da transação da gravação: o FOR UPDATE segura
     * a linha do contador até o commit ou rollback, e assim uma posição posterior espera o desfecho da anterior.
     */
    public long reservarPosicao() {
        long atual = jdbc.queryForObject("SELECT ultima_posicao FROM contador_feed WHERE id = 1 FOR UPDATE",
                Long.class);
        long proxima = atual + 1;
        jdbc.update("UPDATE contador_feed SET ultima_posicao = ? WHERE id = 1", proxima);
        return proxima;
    }

    /** Lê as movimentações com posição estritamente maior que {@code apos}, em ordem crescente. */
    public List<ItemFeed> listarApos(long apos, int limite) {
        return jdbc.query("""
                SELECT e.posicao, e.id AS evento_id, l.id AS lancamento_id, l.tipo,
                       l.valor_centavos, l.data_referencia, l.registrado_em
                FROM evento_outbox e
                JOIN lancamento l ON l.id = e.lancamento_id
                WHERE e.posicao > ?
                ORDER BY e.posicao
                LIMIT ?
                """, FeedRepository::mapear, apos, limite);
    }

    private static ItemFeed mapear(ResultSet rs, int linha) throws SQLException {
        return new ItemFeed(
                rs.getLong("posicao"),
                rs.getObject("evento_id", UUID.class),
                rs.getObject("lancamento_id", UUID.class),
                TipoLancamento.valueOf(rs.getString("tipo")),
                rs.getLong("valor_centavos"),
                rs.getObject("data_referencia", LocalDate.class),
                rs.getTimestamp("registrado_em").toInstant());
    }
}
