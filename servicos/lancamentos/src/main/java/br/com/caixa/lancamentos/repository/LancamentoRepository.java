package br.com.caixa.lancamentos.repository;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import br.com.caixa.lancamentos.domain.Lancamento;
import br.com.caixa.lancamentos.domain.TipoLancamento;

@Repository
public class LancamentoRepository {

    private static final String COLUNAS = "id, tipo, descricao, valor_centavos, data_referencia, registrado_em";

    /** Leitura: a conta que registrou vem da chave de idempotência, ligada ao lançamento. */
    private static final String SELECIONADAS = "l.id, l.tipo, l.descricao, l.valor_centavos, "
            + "l.data_referencia, l.registrado_em, i.conta AS registrado_por";
    private static final String ORIGEM = "FROM lancamento l LEFT JOIN idempotencia i ON i.lancamento_id = l.id";

    private static final RowMapper<Lancamento> LINHA = (rs, numero) -> new Lancamento(
            rs.getObject("id", UUID.class),
            TipoLancamento.valueOf(rs.getString("tipo")),
            rs.getString("descricao"),
            rs.getLong("valor_centavos"),
            rs.getObject("data_referencia", LocalDate.class),
            rs.getTimestamp("registrado_em").toInstant(),
            rs.getString("registrado_por"));

    private final JdbcTemplate jdbc;

    public LancamentoRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void inserir(Lancamento lancamento) {
        jdbc.update("INSERT INTO lancamento (" + COLUNAS + ") VALUES (?, ?, ?, ?, ?, ?)",
                lancamento.id(),
                lancamento.tipo().name(),
                lancamento.descricao(),
                lancamento.valorCentavos(),
                Date.valueOf(lancamento.dataReferencia()),
                Timestamp.from(lancamento.registradoEm()));
    }

    public Optional<Lancamento> buscarPorId(UUID id) {
        List<Lancamento> achados = jdbc.query(
                "SELECT " + SELECIONADAS + " " + ORIGEM + " WHERE l.id = ?", LINHA, id);
        return achados.stream().findFirst();
    }

    public List<Lancamento> listar(LocalDate inicio, LocalDate fim) {
        return jdbc.query(
                "SELECT " + SELECIONADAS + " " + ORIGEM + " WHERE l.data_referencia BETWEEN ? AND ? "
                        + "ORDER BY l.registrado_em, l.id",
                LINHA, Date.valueOf(inicio), Date.valueOf(fim));
    }
}
