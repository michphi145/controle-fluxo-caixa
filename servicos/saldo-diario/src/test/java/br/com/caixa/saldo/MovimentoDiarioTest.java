package br.com.caixa.saldo;

import static br.com.caixa.saldo.mensageria.TopologiaConsumo.EXCHANGE;
import static br.com.caixa.saldo.mensageria.TopologiaConsumo.FILA;
import static br.com.caixa.saldo.mensageria.TopologiaConsumo.FILA_FALHAS;
import static br.com.caixa.saldo.mensageria.TopologiaConsumo.ROUTING_KEY;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import br.com.caixa.saldo.mensageria.EventoMovimentacao;

/**
 * Consulta do movimento diário (spec 03, M1 a M7, M10 e M11). Os lançamentos entram pela fila,
 * como no fluxo real, e a consulta é feita pela API com HTTP Basic.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class MovimentoDiarioTest {

    private static final LocalDate D1 = LocalDate.of(2026, 12, 7);
    private static final LocalDate D2 = LocalDate.of(2026, 12, 8);
    private static final LocalDate D3 = LocalDate.of(2026, 12, 9);
    private static final Instant REGISTRADO = Instant.parse("2026-12-08T12:00:00Z");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("saldo");

    @Container
    static final RabbitMQContainer RABBIT = new RabbitMQContainer("rabbitmq:3.13-alpine")
            .withAdminUser(variavelDeTeste("RABBITMQ_USUARIO"))
            .withAdminPassword(variavelDeTeste("RABBITMQ_SENHA"));

    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry registro) {
        registro.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registro.add("spring.datasource.username", POSTGRES::getUsername);
        registro.add("spring.datasource.password", POSTGRES::getPassword);
        registro.add("spring.rabbitmq.host", RABBIT::getHost);
        registro.add("spring.rabbitmq.port", RABBIT::getAmqpPort);
        registro.add("spring.rabbitmq.username", () -> variavelDeTeste("RABBITMQ_USUARIO"));
        registro.add("spring.rabbitmq.password", () -> variavelDeTeste("RABBITMQ_SENHA"));
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private RabbitTemplate rabbit;

    @BeforeEach
    void zerarEstado() {
        jdbc.update("TRUNCATE projecao_diaria, eventos_processados");
        rabbit.execute(canal -> {
            canal.queuePurge(FILA);
            canal.queuePurge(FILA_FALHAS);
            return null;
        });
    }

    @Test
    void creditoEDebitoAlteramOMovimentoDaData() throws Exception {
        lancar("CREDITO", 10_000, D1);
        lancar("DEBITO", 4_000, D1);

        consultaData(D1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creditosCentavos").value(10_000))
                .andExpect(jsonPath("$.debitosCentavos").value(4_000))
                .andExpect(jsonPath("$.movimentoLiquidoCentavos").value(6_000));
    }

    @Test
    void diaSemMovimentoRetornaZero() throws Exception {
        consultaData(D3)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(D3.toString()))
                .andExpect(jsonPath("$.creditosCentavos").value(0))
                .andExpect(jsonPath("$.debitosCentavos").value(0))
                .andExpect(jsonPath("$.movimentoLiquidoCentavos").value(0));
    }

    @Test
    void retroativoAlteraSoADataAfetada() throws Exception {
        lancar("CREDITO", 5_000, D2);
        lancar("CREDITO", 2_000, D1);

        consultaData(D1).andExpect(jsonPath("$.movimentoLiquidoCentavos").value(2_000));
        consultaData(D2).andExpect(jsonPath("$.movimentoLiquidoCentavos").value(5_000));
        consultaData(D3).andExpect(jsonPath("$.movimentoLiquidoCentavos").value(0));
    }

    @Test
    void consultaPorDataRetornaTresCampos() throws Exception {
        lancar("CREDITO", 300, D1);

        consultaData(D1)
                .andExpect(jsonPath("$.data").value(D1.toString()))
                .andExpect(jsonPath("$.creditosCentavos").value(300))
                .andExpect(jsonPath("$.debitosCentavos").value(0))
                .andExpect(jsonPath("$.movimentoLiquidoCentavos").value(300));
    }

    @Test
    void intervaloIncluiDiasSemMovimento() throws Exception {
        lancar("CREDITO", 100, D2);

        intervalo(D1, D3)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].data").value(D1.toString()))
                .andExpect(jsonPath("$[0].movimentoLiquidoCentavos").value(0))
                .andExpect(jsonPath("$[1].data").value(D2.toString()))
                .andExpect(jsonPath("$[1].creditosCentavos").value(100))
                .andExpect(jsonPath("$[2].data").value(D3.toString()))
                .andExpect(jsonPath("$[2].movimentoLiquidoCentavos").value(0));
    }

    @Test
    void intervaloDe366DiasEAceito() throws Exception {
        intervalo(D1, D1.plusDays(365))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(366));
    }

    @Test
    void intervaloDe367DiasRecebe400() throws Exception {
        intervalo(D1, D1.plusDays(366))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:caixa:problema:periodo-invalido"));
    }

    @Test
    void periodoInvertidoRecebe400() throws Exception {
        intervalo(D3, D1)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:caixa:problema:periodo-invalido"));
    }

    @Test
    void consultaNaoChamaLancamentos() throws Exception {
        // O serviço não tem cliente de Lançamentos. A resposta vem só de projecao_diaria, inserida aqui direto.
        jdbc.update("INSERT INTO projecao_diaria (data, creditos_centavos, debitos_centavos) VALUES (?, 700, 200)",
                D1);

        consultaData(D1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.movimentoLiquidoCentavos").value(500));
    }

    @Test
    void semCredencialRecebe401() throws Exception {
        mvc.perform(get("/api/v1/movimentos-diarios/" + D1))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void contaSemPermissaoRecebe403() throws Exception {
        // Consulta não registra: um POST com a conta de consulta é recusado.
        mvc.perform(post("/api/v1/movimentos-diarios")
                        .with(httpBasic("consulta", variavelDeTeste("CONSULTA_SENHA"))))
                .andExpect(status().isForbidden());

        // Operador também só lê na consulta, e a leitura com ele responde normalmente.
        mvc.perform(get("/api/v1/movimentos-diarios/" + D1)
                        .with(httpBasic("operador", variavelDeTeste("OPERADOR_SENHA"))))
                .andExpect(status().isOk());
    }

    // ----- auxiliares -----

    private ResultActions consultaData(LocalDate data) throws Exception {
        return mvc.perform(get("/api/v1/movimentos-diarios/" + data)
                .with(httpBasic("consulta", variavelDeTeste("CONSULTA_SENHA"))));
    }

    private ResultActions intervalo(LocalDate inicio, LocalDate fim) throws Exception {
        return mvc.perform(get("/api/v1/movimentos-diarios")
                .param("inicio", inicio.toString())
                .param("fim", fim.toString())
                .with(httpBasic("consulta", variavelDeTeste("CONSULTA_SENHA"))));
    }

    /** Publica um lançamento na fila e espera o consumidor aplicá-lo, para que a consulta veja o efeito. */
    private void lancar(String tipo, long valorCentavos, LocalDate dataReferencia) {
        int antes = contarEventos();
        rabbit.convertAndSend(EXCHANGE, ROUTING_KEY, new EventoMovimentacao(
                UUID.randomUUID(), 1, UUID.randomUUID(), REGISTRADO, dataReferencia, tipo, valorCentavos));
        esperar(() -> contarEventos() == antes + 1);
    }

    private int contarEventos() {
        Integer total = jdbc.queryForObject("SELECT COUNT(*) FROM eventos_processados", Integer.class);
        return total;
    }

    private static void esperar(BooleanSupplier condicao) {
        long limite = System.currentTimeMillis() + 15_000;
        while (!condicao.getAsBoolean()) {
            if (System.currentTimeMillis() > limite) {
                throw new AssertionError("Lançamento não aplicado em 15 s");
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException erro) {
                Thread.currentThread().interrupt();
                throw new AssertionError("Espera interrompida", erro);
            }
        }
    }

    static String variavelDeTeste(String nome) {
        String valor = System.getenv(nome);
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException(nome + " não definida. O Surefire do pom.xml deveria fornecê-la.");
        }
        return valor;
    }
}
