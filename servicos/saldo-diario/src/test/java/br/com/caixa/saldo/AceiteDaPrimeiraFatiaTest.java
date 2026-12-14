package br.com.caixa.saldo;

import static br.com.caixa.saldo.mensageria.TopologiaConsumo.EXCHANGE;
import static br.com.caixa.saldo.mensageria.TopologiaConsumo.FILA;
import static br.com.caixa.saldo.mensageria.TopologiaConsumo.FILA_FALHAS;
import static br.com.caixa.saldo.mensageria.TopologiaConsumo.ROUTING_KEY;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import br.com.caixa.saldo.mensageria.EventoMovimentacao;

/**
 * Aceite da primeira fatia (plano da primeira fatia, passo 6; spec 05): crédito de R$ 100,00 e débito de R$ 40,00
 * na mesma data, consulta de R$ 60,00 pela API, e reentrega do débito que mantém R$ 60,00.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AceiteDaPrimeiraFatiaTest {

    private static final LocalDate DATA = LocalDate.of(2026, 12, 7);
    private static final LocalDate OUTRA_DATA = LocalDate.of(2026, 12, 8);
    private static final Instant REGISTRADO = Instant.parse("2026-12-07T12:00:00Z");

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
    void creditoDeCemMenosDebitoDeQuarentaDaSessenta() throws Exception {
        UUID credito = UUID.randomUUID();
        UUID debito = UUID.randomUUID();
        publicar(credito, "CREDITO", 10_000, DATA);
        publicar(debito, "DEBITO", 4_000, DATA);
        esperar(() -> contarEventos() == 2);

        consultaData(DATA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creditosCentavos").value(10_000))
                .andExpect(jsonPath("$.debitosCentavos").value(4_000))
                .andExpect(jsonPath("$.movimentoLiquidoCentavos").value(6_000));

        // Reenvio do débito com o mesmo id. A fila é sequencial, então o marcador só chega depois da reentrega.
        publicar(debito, "DEBITO", 4_000, DATA);
        publicar(UUID.randomUUID(), "CREDITO", 1, OUTRA_DATA);
        esperar(() -> contarEventos() == 3);

        consultaData(DATA)
                .andExpect(jsonPath("$.debitosCentavos").value(4_000))
                .andExpect(jsonPath("$.movimentoLiquidoCentavos").value(6_000));
    }

    // ----- auxiliares -----

    private void publicar(UUID id, String tipo, long valorCentavos, LocalDate dataReferencia) {
        rabbit.convertAndSend(EXCHANGE, ROUTING_KEY, new EventoMovimentacao(
                id, 1, UUID.randomUUID(), REGISTRADO, dataReferencia, tipo, valorCentavos));
    }

    private org.springframework.test.web.servlet.ResultActions consultaData(LocalDate data) throws Exception {
        return mvc.perform(get("/api/v1/movimentos-diarios/" + data)
                .with(httpBasic("consulta", variavelDeTeste("CONSULTA_SENHA"))));
    }

    private int contarEventos() {
        Integer total = jdbc.queryForObject("SELECT COUNT(*) FROM eventos_processados", Integer.class);
        return total;
    }

    private static void esperar(BooleanSupplier condicao) {
        long limite = System.currentTimeMillis() + 15_000;
        while (!condicao.getAsBoolean()) {
            if (System.currentTimeMillis() > limite) {
                throw new AssertionError("Evento não aplicado em 15 s");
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
