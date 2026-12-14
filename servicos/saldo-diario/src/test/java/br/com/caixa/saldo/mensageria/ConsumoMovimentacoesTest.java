package br.com.caixa.saldo.mensageria;

import static br.com.caixa.saldo.mensageria.TopologiaConsumo.EXCHANGE;
import static br.com.caixa.saldo.mensageria.TopologiaConsumo.FILA;
import static br.com.caixa.saldo.mensageria.TopologiaConsumo.FILA_FALHAS;
import static br.com.caixa.saldo.mensageria.TopologiaConsumo.ROUTING_KEY;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import br.com.caixa.saldo.service.FalhaInjetada;

/**
 * Consumo dos eventos pela fila (spec 03, M8 e M9; plano da primeira fatia, passo 4 e cenário F4).
 * Os testes publicam no mesmo exchange do publicador de Lançamentos e leem a projeção direto do banco.
 */
@SpringBootTest(properties = {
        // Espera curta para o teste de DLQ. Os valores de produção (5 s e 15 s) estão no application.yml.
        "spring.rabbitmq.listener.simple.retry.initial-interval=100ms",
        "spring.rabbitmq.listener.simple.retry.max-interval=200ms"})
@Testcontainers
class ConsumoMovimentacoesTest {

    private static final LocalDate D1 = LocalDate.of(2026, 12, 7);
    private static final Instant REGISTRADO = Instant.parse("2026-12-08T12:00:00Z");
    private static final String CREDITO = "CREDITO";
    private static final String DEBITO = "DEBITO";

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
    private RabbitTemplate rabbit;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private FalhaInjetada falhas;

    @BeforeEach
    void zerarEstado() {
        jdbc.update("TRUNCATE projecao_diaria, eventos_processados");
        falhas.definir(null);
        rabbit.execute(canal -> {
            canal.queuePurge(FILA);
            canal.queuePurge(FILA_FALHAS);
            return null;
        });
    }

    @Test
    void creditoEDebitoDaFilaAlteramOMovimentoDaData() throws Exception {
        publicar(UUID.randomUUID(), 1, CREDITO, 10_000, D1);
        publicar(UUID.randomUUID(), 1, DEBITO, 4_000, D1);

        esperar(() -> contarEventos() == 2);

        assertThat(creditos(D1)).isEqualTo(10_000L);
        assertThat(debitos(D1)).isEqualTo(4_000L);
    }

    @Test
    void reentregaDoMesmoEventoNaoAlteraOValor() throws Exception {
        UUID evento = UUID.randomUUID();
        publicar(evento, 1, CREDITO, 1_000, D1);
        publicar(evento, 1, CREDITO, 1_000, D1);
        // A fila tem um consumidor, então o marcador só é processado depois da reentrega.
        publicar(UUID.randomUUID(), 1, CREDITO, 1, D1);

        esperar(() -> contarEventos() == 2);

        assertThat(creditos(D1)).isEqualTo(1_001L);
    }

    @Test
    void falhaAntesDoCommitVaiParaDlqEReenvioComOMesmoIdAplicaUmaVez() throws Exception {
        UUID evento = UUID.randomUUID();
        falhas.definir(evento);
        publicar(evento, 1, CREDITO, 5_000, D1);

        Message naDlq = esperarMensagem(FILA_FALHAS);

        // Antes do commit nada foi aplicado: nem a projeção, nem o registro de idempotência.
        assertThat(contarEventos()).isZero();
        assertThat(creditos(D1)).isZero();

        // Corrige a causa e reenvia a mesma mensagem, com o mesmo id.
        falhas.definir(null);
        rabbit.send(FILA, naDlq);

        esperar(() -> contarEventos() == 1);
        assertThat(creditos(D1)).isEqualTo(5_000L);
    }

    @Test
    void versaoOuTipoDesconhecidosVaoParaDlqSemEfeito() throws Exception {
        publicar(UUID.randomUUID(), 2, CREDITO, 1_000, D1);
        publicar(UUID.randomUUID(), 1, "ESTORNO", 1_000, D1);

        esperarMensagem(FILA_FALHAS);
        esperarMensagem(FILA_FALHAS);

        assertThat(contarEventos()).isZero();
        assertThat(creditos(D1)).isZero();
        assertThat(debitos(D1)).isZero();
    }

    // ----- auxiliares -----

    private void publicar(UUID id, int versao, String tipo, long valorCentavos, LocalDate dataReferencia) {
        rabbit.convertAndSend(EXCHANGE, ROUTING_KEY,
                new EventoMovimentacao(id, versao, UUID.randomUUID(), REGISTRADO, dataReferencia, tipo, valorCentavos));
    }

    private Message esperarMensagem(String fila) {
        Message mensagem = rabbit.receive(fila, 15_000);
        assertThat(mensagem).as("mensagem em %s", fila).isNotNull();
        return mensagem;
    }

    private static void esperar(BooleanSupplier condicao) throws InterruptedException {
        long limite = System.currentTimeMillis() + 15_000;
        while (!condicao.getAsBoolean()) {
            if (System.currentTimeMillis() > limite) {
                throw new AssertionError("Condição não atingida em 15 s");
            }
            Thread.sleep(50);
        }
    }

    private int contarEventos() {
        Integer total = jdbc.queryForObject("SELECT COUNT(*) FROM eventos_processados", Integer.class);
        return total;
    }

    private long creditos(LocalDate data) {
        Long valor = jdbc.queryForObject(
                "SELECT COALESCE(SUM(creditos_centavos), 0) FROM projecao_diaria WHERE data = ?", Long.class, data);
        return valor;
    }

    private long debitos(LocalDate data) {
        Long valor = jdbc.queryForObject(
                "SELECT COALESCE(SUM(debitos_centavos), 0) FROM projecao_diaria WHERE data = ?", Long.class, data);
        return valor;
    }

    static String variavelDeTeste(String nome) {
        String valor = System.getenv(nome);
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException(nome + " não definida. O Surefire do pom.xml deveria fornecê-la.");
        }
        return valor;
    }
}
