package br.com.caixa.lancamentos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import br.com.caixa.lancamentos.domain.Lancamento;
import br.com.caixa.lancamentos.domain.TipoLancamento;
import br.com.caixa.lancamentos.repository.EventoOutboxRepository;
import br.com.caixa.lancamentos.service.LancamentoService;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class LancamentosTest {

    /** 2026-12-09, 12h em São Paulo. */
    // Com frações de nanossegundos de propósito: o banco guarda só microssegundos.
    static final Instant INICIO = Instant.parse("2026-12-09T15:00:00.123456789Z");
    static final LocalDate HOJE = LocalDate.of(2026, 12, 9);

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    LancamentoService service;

    @Autowired
    RelogioFixo relogio;

    @SpyBean
    EventoOutboxRepository outbox;

    @BeforeEach
    void preparar() {
        relogio.ajustar(INICIO);
        jdbc.update("DELETE FROM evento_outbox");
        jdbc.update("DELETE FROM idempotencia");
        jdbc.update("DELETE FROM lancamento");
    }

    @Test
    void registraLancamentoEOutboxENaChaveNaMesmaTransacao() throws Exception {
        registrarComoOperador("chave-1", corpo("Venda", 10000, HOJE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.valorCentavos").value(10000));

        assertThat(contar("lancamento")).isEqualTo(1);
        assertThat(contar("evento_outbox")).isEqualTo(1);
        assertThat(contar("idempotencia")).isEqualTo(1);
    }

    @Test
    void operadorRegistraELista() throws Exception {
        registrarComoOperador("chave-lista", corpo("Venda", 10000, HOJE))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/lancamentos")
                        .param("inicio", HOJE.minusDays(1).toString())
                        .param("fim", HOJE.toString())
                        .with(httpBasic("operador", "operador-local")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].valorCentavos").value(10000));
    }

    @Test
    void lancamentoRegistraQuemRegistrouNaRespostaEPelaListagem() throws Exception {
        registrarComoOperador("chave-autor", corpo("Venda", 10000, HOJE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.registradoPor").value("operador"));

        mvc.perform(get("/api/v1/lancamentos")
                        .param("inicio", HOJE.minusDays(1).toString())
                        .param("fim", HOJE.toString())
                        .with(httpBasic("operador", "operador-local")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].registradoPor").value("operador"));
    }

    @Test
    void falhaNaOutboxDesfazLancamentoEChave() {
        doThrow(new IllegalStateException("falha simulada na outbox")).when(outbox).inserir(any());

        assertThatThrownBy(() -> registrarComoOperador("chave-falha", corpo("Venda", 10000, HOJE)))
                .hasRootCauseInstanceOf(IllegalStateException.class);

        assertThat(contar("lancamento")).isZero();
        assertThat(contar("evento_outbox")).isZero();
        assertThat(contar("idempotencia")).isZero();
    }

    @Test
    void janelaAceitaOntemERecusaAnteontemEFuturo() throws Exception {
        registrarComoOperador("chave-d1", corpo("Ontem", 100, HOJE.minusDays(1)))
                .andExpect(status().isCreated());

        registrarComoOperador("chave-d2", corpo("Anteontem", 100, HOJE.minusDays(2)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.type").value("urn:caixa:problema:data-fora-da-janela"));

        registrarComoOperador("chave-futura", corpo("Futura", 100, HOJE.plusDays(1)))
                .andExpect(status().isUnprocessableEntity());

        assertThat(contar("lancamento")).isEqualTo(1);
    }

    @Test
    void chaveEhPorEstabelecimentoNaoPorConta() {
        Lancamento primeiro = service.registrar("operador", "chave-escopo", TipoLancamento.CREDITO, "Venda", 500, HOJE);
        Lancamento repetido = service.registrar("outra-conta", "chave-escopo", TipoLancamento.CREDITO, "Venda", 500, HOJE);

        assertThat(repetido.id()).isEqualTo(primeiro.id());
        assertThat(contar("lancamento")).isEqualTo(1);
    }

    @Test
    void chaveAusenteOuEmBrancoRecebe400() throws Exception {
        registrarComoOperador(null, corpo("Venda", 100, HOJE)).andExpect(status().isBadRequest());
        registrarComoOperador("   ", corpo("Venda", 100, HOJE)).andExpect(status().isBadRequest());

        assertThat(contar("lancamento")).isZero();
    }

    @Test
    void mesmaChaveMesmoConteudoDevolveAOriginal() throws Exception {
        String primeira = registrarComoOperador("chave-2", corpo("Venda", 10000, HOJE))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String segunda = registrarComoOperador("chave-2", corpo("Venda", 10000, HOJE))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        assertThat(segunda).isEqualTo(primeira);
        assertThat(contar("lancamento")).isEqualTo(1);
        assertThat(contar("evento_outbox")).isEqualTo(1);
    }

    @Test
    void mesmaChaveConteudoDiferenteRecusa() throws Exception {
        registrarComoOperador("chave-3", corpo("Venda", 10000, HOJE)).andExpect(status().isCreated());

        registrarComoOperador("chave-3", corpo("Venda", 20000, HOJE))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.type").value("urn:caixa:problema:conflito-de-idempotencia"));

        assertThat(contar("lancamento")).isEqualTo(1);
    }

    @Test
    void repeticaoAposJanelaDevolveOriginal() throws Exception {
        String primeira = registrarComoOperador("chave-4", corpo("Venda", 10000, HOJE))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        // Dois dias depois, a data de HOJE já saiu da janela de DC2 (D−1 a D).
        relogio.ajustar(INICIO.plus(Duration.ofDays(2)));

        String segunda = registrarComoOperador("chave-4", corpo("Venda", 10000, HOJE))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        assertThat(segunda).isEqualTo(primeira);
        assertThat(contar("lancamento")).isEqualTo(1);
    }

    @Test
    void pedidosSimultaneosComMesmaChaveGeramUmLancamento() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CyclicBarrier barreira = new CyclicBarrier(2);
            Callable<Lancamento> pedido = () -> {
                barreira.await();
                return service.registrar("operador", "chave-simultanea", TipoLancamento.CREDITO, "Venda", 500, HOJE);
            };
            List<Future<Lancamento>> resultados = pool.invokeAll(List.of(pedido, pedido));

            // Os dois pedidos devolvem o mesmo registro, campo a campo, incluindo registradoEm.
            assertThat(resultados.get(1).get()).isEqualTo(resultados.get(0).get());
        } finally {
            pool.shutdownNow();
        }

        assertThat(contar("lancamento")).isEqualTo(1);
        assertThat(contar("evento_outbox")).isEqualTo(1);
        assertThat(contar("idempotencia")).isEqualTo(1);
    }

    @Test
    void contaDeConsultaListaMasNaoRegistra() throws Exception {
        mvc.perform(get("/api/v1/lancamentos")
                        .param("inicio", HOJE.toString())
                        .param("fim", HOJE.toString())
                        .with(httpBasic("consulta", "consulta-local")))
                .andExpect(status().isOk());

        registrar("consulta", "consulta-local", "chave-consulta", corpo("Venda", 100, HOJE))
                .andExpect(status().isForbidden());

        assertThat(contar("lancamento")).isZero();
    }

    @Test
    void semCredencialRecebe401() throws Exception {
        mvc.perform(get("/api/v1/lancamentos")
                        .param("inicio", HOJE.toString())
                        .param("fim", HOJE.toString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void periodoComInicioPosteriorAFimRecebe400() throws Exception {
        mvc.perform(get("/api/v1/lancamentos")
                        .param("inicio", HOJE.toString())
                        .param("fim", HOJE.minusDays(1).toString())
                        .with(httpBasic("operador", "operador-local")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:caixa:problema:periodo-invalido"));
    }

    @Test
    void senhaInvalidaRecebe401() throws Exception {
        registrar("operador", "senha-errada", "chave-5", corpo("Venda", 100, HOJE))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions registrarComoOperador(String chave, String json) throws Exception {
        return registrar("operador", "operador-local", chave, json);
    }

    private ResultActions registrar(String usuario, String senha, String chave, String json) throws Exception {
        MockHttpServletRequestBuilder requisicao = post("/api/v1/lancamentos")
                .with(httpBasic(usuario, senha))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json);
        if (chave != null) {
            requisicao.header("Idempotency-Key", chave);
        }
        return mvc.perform(requisicao);
    }

    private static String corpo(String descricao, long valorCentavos, LocalDate dataReferencia) {
        return """
                {"tipo":"CREDITO","descricao":"%s","valorCentavos":%d,"dataReferencia":"%s"}
                """.formatted(descricao, valorCentavos, dataReferencia);
    }

    private long contar(String tabela) {
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela, Long.class);
        return total;
    }

    /** Relógio controlado nos testes. A data de negócio continua sendo calculada em São Paulo. */
    static final class RelogioFixo extends Clock {

        private volatile Instant instante;

        RelogioFixo(Instant instante) {
            this.instante = instante;
        }

        void ajustar(Instant novo) {
            this.instante = novo;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instante;
        }
    }

    @TestConfiguration
    static class ConfiguracaoDeTeste {

        @Bean
        @Primary
        RelogioFixo relogioFixo() {
            return new RelogioFixo(INICIO);
        }
    }
}
