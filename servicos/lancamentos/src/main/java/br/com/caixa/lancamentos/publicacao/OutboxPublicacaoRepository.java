package br.com.caixa.lancamentos.publicacao;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import br.com.caixa.lancamentos.domain.TipoLancamento;

@Repository
public class OutboxPublicacaoRepository {

    private static final int TAMANHO_MAXIMO_ERRO = 500;

    private static final String SQL_PENDENTES = """
            SELECT e.id, e.lancamento_id, e.criado_em, l.data_referencia, l.tipo, l.valor_centavos, e.tentativas
            FROM evento_outbox e
            JOIN lancamento l ON l.id = e.lancamento_id
            WHERE e.publicado_em IS NULL
              AND (e.proxima_tentativa_em IS NULL OR e.proxima_tentativa_em <= ?)
            ORDER BY e.criado_em, e.id
            LIMIT ?
            """;

    private final JdbcTemplate jdbc;

    public OutboxPublicacaoRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Pendentes cuja espera já venceu, em ordem de criação. Um evento em espera não bloqueia os seguintes. */
    public List<EventoPendente> pendentes(Instant agora, int lote) {
        return jdbc.query(SQL_PENDENTES,
                (rs, linha) -> new EventoPendente(
                        rs.getObject("id", UUID.class),
                        rs.getObject("lancamento_id", UUID.class),
                        rs.getTimestamp("criado_em").toInstant(),
                        rs.getObject("data_referencia", LocalDate.class),
                        TipoLancamento.valueOf(rs.getString("tipo")),
                        rs.getLong("valor_centavos"),
                        rs.getInt("tentativas")),
                Timestamp.from(agora), lote);
    }

    /** Só é chamado depois da confirmação e do roteamento. */
    public void marcarPublicado(UUID id, Instant instante) {
        jdbc.update("UPDATE evento_outbox SET publicado_em = ? WHERE id = ? AND publicado_em IS NULL",
                Timestamp.from(instante), id);
    }

    public void registrarFalha(UUID id, String erro, Instant proximaTentativaEm) {
        String texto = erro != null && erro.length() > TAMANHO_MAXIMO_ERRO
                ? erro.substring(0, TAMANHO_MAXIMO_ERRO)
                : erro;
        jdbc.update("UPDATE evento_outbox SET tentativas = tentativas + 1, ultimo_erro = ?, "
                + "proxima_tentativa_em = ? WHERE id = ? AND publicado_em IS NULL",
                texto, Timestamp.from(proximaTentativaEm), id);
    }
}
