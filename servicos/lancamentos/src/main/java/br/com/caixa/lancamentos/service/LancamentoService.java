package br.com.caixa.lancamentos.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import br.com.caixa.lancamentos.domain.ConflitoDeIdempotenciaException;
import br.com.caixa.lancamentos.domain.DataForaDaJanelaException;
import br.com.caixa.lancamentos.domain.EventoOutbox;
import br.com.caixa.lancamentos.domain.Lancamento;
import br.com.caixa.lancamentos.domain.TipoLancamento;
import br.com.caixa.lancamentos.repository.EventoOutboxRepository;
import br.com.caixa.lancamentos.repository.IdempotenciaRepository;
import br.com.caixa.lancamentos.repository.IdempotenciaRepository.Registro;
import br.com.caixa.lancamentos.repository.LancamentoRepository;

@Service
public class LancamentoService {

    static final ZoneId FUSO_NEGOCIO = ZoneId.of("America/Sao_Paulo");

    /** DC2: D−1 a D. Um lançamento pode ser de hoje ou de ontem, pelo calendário de São Paulo. */
    static final long DIAS_ANTERIORES_PERMITIDOS = 1;

    private final LancamentoRepository lancamentos;
    private final EventoOutboxRepository outbox;
    private final IdempotenciaRepository idempotencia;
    private final TransactionTemplate transacao;
    private final Clock relogio;
    private final String estabelecimento;

    public LancamentoService(LancamentoRepository lancamentos, EventoOutboxRepository outbox,
            IdempotenciaRepository idempotencia, PlatformTransactionManager gerenciador,
            Clock relogio, @Value("${caixa.estabelecimento:estabelecimento-local}") String estabelecimento) {
        this.lancamentos = lancamentos;
        this.outbox = outbox;
        this.idempotencia = idempotencia;
        this.transacao = new TransactionTemplate(gerenciador);
        this.relogio = relogio;
        this.estabelecimento = estabelecimento;
    }

    /**
     * Registra um lançamento. A chave de idempotência é escopada pelo estabelecimento (spec 01).
     * A conta autenticada fica registrada na chave, para auditoria, mas não define o escopo.
     * Uma repetição devolve a resposta original, ou recusa se o conteúdo for diferente.
     * A verificação da chave vem antes da janela de datas (spec 01, CA6).
     */
    public Lancamento registrar(String conta, String chave, TipoLancamento tipo, String descricao,
            long valorCentavos, LocalDate dataReferencia) {
        String hash = hashDoConteudo(tipo, descricao, valorCentavos, dataReferencia);

        Optional<Registro> existente = idempotencia.buscar(estabelecimento, chave);
        if (existente.isPresent()) {
            return resolverRepeticao(existente.get(), hash);
        }
        try {
            return transacao.execute(status ->
                    gravar(conta, chave, hash, tipo, descricao, valorCentavos, dataReferencia));
        } catch (ChaveJaUsada concorrente) {
            // Outro pedido com a mesma chave confirmou primeiro, e esta transação foi desfeita.
            // A leitura abaixo encontra a resposta original.
            Registro gravado = idempotencia.buscar(estabelecimento, chave)
                    .orElseThrow(() -> new IllegalStateException("Chave não encontrada após conflito."));
            return resolverRepeticao(gravado, hash);
        }
    }

    private Lancamento gravar(String conta, String chave, String hash, TipoLancamento tipo, String descricao,
            long valorCentavos, LocalDate dataReferencia) {
        LocalDate hoje = LocalDate.ofInstant(Instant.now(relogio), FUSO_NEGOCIO);
        if (dataReferencia.isAfter(hoje) || dataReferencia.isBefore(hoje.minusDays(DIAS_ANTERIORES_PERMITIDOS))) {
            throw new DataForaDaJanelaException(
                    "A data de referência deve estar entre ontem e hoje, pelo calendário de São Paulo.");
        }

        UUID id = UUID.randomUUID();
        // O PostgreSQL guarda microssegundos. Truncar aqui faz a resposta em memória igualar a lida do banco.
        Instant agora = Instant.now(relogio).truncatedTo(ChronoUnit.MICROS);
        if (idempotencia.tentarInserir(estabelecimento, conta, chave, hash, id, agora) == 0) {
            throw new ChaveJaUsada();
        }
        Lancamento lancamento = new Lancamento(id, tipo, descricao, valorCentavos, dataReferencia, agora, conta);
        lancamentos.inserir(lancamento);
        outbox.inserir(new EventoOutbox(UUID.randomUUID(), id, agora));
        return lancamento;
    }

    private Lancamento resolverRepeticao(Registro registro, String hash) {
        if (!registro.hashRequisicao().equals(hash)) {
            throw new ConflitoDeIdempotenciaException();
        }
        return lancamentos.buscarPorId(registro.lancamentoId())
                .orElseThrow(() -> new IllegalStateException("Lançamento da chave de idempotência não encontrado."));
    }

    public List<Lancamento> listar(LocalDate inicio, LocalDate fim) {
        return lancamentos.listar(inicio, fim);
    }

    static String hashDoConteudo(TipoLancamento tipo, String descricao, long valorCentavos, LocalDate dataReferencia) {
        // A descrição vai por último: os demais campos têm formato fixo e nenhum contém quebra de linha.
        String canonico = tipo.name() + "\n" + valorCentavos + "\n" + dataReferencia + "\n" + descricao;
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha256.digest(canonico.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível na JVM.", e);
        }
    }

    /** Sinal interno: a chave foi gravada por outro pedido, e a transação atual deve ser desfeita. */
    private static final class ChaveJaUsada extends RuntimeException {
        ChaveJaUsada() {
            super("chave de idempotência já gravada por outro pedido");
        }
    }
}
