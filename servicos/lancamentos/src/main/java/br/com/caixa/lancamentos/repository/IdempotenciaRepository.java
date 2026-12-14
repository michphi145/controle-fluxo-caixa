package br.com.caixa.lancamentos.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class IdempotenciaRepository {

    public record Registro(String hashRequisicao, UUID lancamentoId) {
    }

    private final JdbcTemplate jdbc;

    public IdempotenciaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Tenta gravar a chave do estabelecimento. Devolve 0 quando a chave já existe, sem alterar a linha existente.
     * Se outra transação ainda estiver gravando a mesma chave, este comando espera o commit dela.
     * A conta fica registrada só para auditoria.
     */
    public int tentarInserir(String estabelecimento, String conta, String chave, String hashRequisicao,
            UUID lancamentoId, Instant criadoEm) {
        return jdbc.update(
                "INSERT INTO idempotencia (estabelecimento, conta, chave, hash_requisicao, lancamento_id, criado_em) "
                        + "VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT (estabelecimento, chave) DO NOTHING",
                estabelecimento, conta, chave, hashRequisicao, lancamentoId, Timestamp.from(criadoEm));
    }

    public Optional<Registro> buscar(String estabelecimento, String chave) {
        List<Registro> achados = jdbc.query(
                "SELECT hash_requisicao, lancamento_id FROM idempotencia WHERE estabelecimento = ? AND chave = ?",
                (rs, numero) -> new Registro(
                        rs.getString("hash_requisicao").strip(),
                        rs.getObject("lancamento_id", UUID.class)),
                estabelecimento, chave);
        return achados.stream().findFirst();
    }
}
