package br.com.caixa.lancamentos.publicacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import br.com.caixa.lancamentos.domain.TipoLancamento;
import br.com.caixa.lancamentos.service.LancamentoService;

/**
 * Cenários de publicação da outbox (spec 05, passo 3). Banco e broker vazios no início de cada classe.
 * O ciclo agendado fica longe; o teste chama publicarPendentes() diretamente.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "caixa.publicador.intervalo-ms=3600000")
@ActiveProfiles("publicador")
@Testcontainers
class PublicacaoTest {

    /** 2026-12-09, 12h em São Paulo. A janela D-1..D depende do relógio, por isso ele é fixo. */
    static final Instant INICIO = Instant.parse("2026-12-09T15:00:00Z");
    static final LocalDate HOJE = LocalDate.of(2026, 12, 9);
    static final String FILA = TopologiaRabbit.FILA;

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    /** Mesmas variáveis para o contêiner e para o cliente. Os valores de teste vêm do Surefire (pom.xml). */
    static final String USUARIO_RABBIT = variavelDeTeste("RABBITMQ_USUARIO");
    static final String SENHA_RABBIT = variavelDeTeste("RABBITMQ_SENHA");

    @Container
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:3.13-alpine")
            .withAdminUser(USUARIO_RABBIT)
            .withAdminPassword(SENHA_RABBIT);

    static String variavelDeTeste(String nome) {
        String valor = System.getenv(nome);
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException(nome + " não definida. O Surefire do pom.xml deveria fornecê-la.");
        }
        return valor;
    }

    @DynamicPropertySource
    static void propriedadesDoBroker(DynamicPropertyRegistry registro) {
        registro.add("spring.rabbitmq.host", rabbit::getHost);
        registro.add("spring.rabbitmq.port", rabbit::getAmqpPort);
        registro.add("spring.rabbitmq.username", () -> USUARIO_RABBIT);
        registro.add("spring.rabbitmq.password", () -> SENHA_RABBIT);
    }

    @Autowired
    LancamentoService lancamentos;
    @Autowired
    RelogioAjustavel relogio;
    @Autowired
    ApplicationContext contexto;
    @Autowired
    PublicadorPendentes publicadorPendentes;
    @Autowired
    RabbitTemplate rabbitTemplate;
    @Autowired
    AmqpAdmin amqpAdmin;
    @Autowired
    JdbcTemplate jdbc;

    @SpyBean
    PublicadorDeEventos publicadorSpy;
    @SpyBean
    OutboxPublicacaoRepository outboxPublicacao;

    @BeforeEach
    void preparar() {
        relogio.ajustar(INICIO);
        jdbc.update("DELETE FROM evento_outbox");
        jdbc.update("DELETE FROM idempotencia");
        jdbc.update("DELETE FROM lancamento");
        amqpAdmin.purgeQueue(FILA, false);
    }

    @Test
    void inicializaSemServidorHttpNemCadeiaDeSeguranca() {
        assertThat(contexto).isNotInstanceOf(WebApplicationContext.class);
        assertThat(contexto.getBeansOfType(SecurityFilterChain.class)).isEmpty();
    }

    @Test
    void brokerIndisponivelComVariasPendenciasTentaUmEventoPorCiclo() {
        // 30 pendências. Cada ciclo tenta um evento, o primeiro elegível, e o lote para na falha.
        for (int i = 0; i < 30; i++) {
            relogio.ajustar(INICIO.plusSeconds(i));
            lancamentos.registrar("operador", "chave-massa-" + i, TipoLancamento.CREDITO, "Venda", 100 + i, HOJE);
        }
        doThrow(new FalhaDePublicacaoException("Broker indisponível", true, null))
                .when(publicadorSpy).publicar(any());

        for (int ciclo = 0; ciclo < 30; ciclo++) {
            relogio.ajustar(INICIO.plusSeconds(100 + ciclo));
            assertThat(publicadorPendentes.publicarPendentes()).isZero();
        }

        // Carga constante: uma tentativa por ciclo, nenhuma publicada, nenhuma marcada.
        verify(publicadorSpy, times(30)).publicar(any());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM evento_outbox WHERE publicado_em IS NULL", Integer.class))
                .isEqualTo(30);
        assertThat(jdbc.queryForObject("SELECT SUM(tentativas) FROM evento_outbox", Integer.class)).isEqualTo(30);
    }

    @Test
    void publicaComOMesmoIdDaOutboxESoMarcaDepoisDaConfirmacao() {
        lancamentos.registrar("operador", "chave-publica", TipoLancamento.CREDITO, "Venda", 10000, HOJE);
        UUID idOutbox = jdbc.queryForObject("SELECT id FROM evento_outbox", UUID.class);

        int publicados = publicadorPendentes.publicarPendentes();

        assertThat(publicados).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT publicado_em IS NOT NULL FROM evento_outbox", Boolean.class))
                .isTrue();

        Message mensagem = rabbitTemplate.receive(FILA, 5000);
        assertThat(mensagem).isNotNull();
        EventoLancamentoRegistrado evento = (EventoLancamentoRegistrado) new Jackson2JsonMessageConverter()
                .fromMessage(mensagem);
        assertThat(evento.id()).isEqualTo(idOutbox);
        assertThat(evento.versao()).isEqualTo(1);
        assertThat(evento.valorCentavos()).isEqualTo(10000);
        assertThat(evento.tipo()).isEqualTo(TipoLancamento.CREDITO);
        assertThat(evento.dataReferencia()).isEqualTo(HOJE);
    }

    @Test
    void brokerIndisponivelDeixaEventoPendenteComFalhaRegistrada() {
        lancamentos.registrar("operador", "chave-broker", TipoLancamento.DEBITO, "Tarifa", 4000, HOJE);
        doThrow(new FalhaDePublicacaoException("Broker indisponível", true, null))
                .doCallRealMethod()
                .when(publicadorSpy).publicar(any());

        int primeiro = publicadorPendentes.publicarPendentes();

        assertThat(primeiro).isZero();
        assertThat(jdbc.queryForObject("SELECT publicado_em IS NULL FROM evento_outbox", Boolean.class)).isTrue();
        assertThat(jdbc.queryForObject("SELECT tentativas FROM evento_outbox", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT ultimo_erro FROM evento_outbox", String.class))
                .contains("Broker indisponível");

        // Antes da espera vencer, o evento não é tentado de novo.
        assertThat(publicadorPendentes.publicarPendentes()).isZero();

        // Depois da espera de 5 s, nova tentativa com o mesmo ID.
        relogio.ajustar(INICIO.plusSeconds(6));
        UUID idOutbox = jdbc.queryForObject("SELECT id FROM evento_outbox", UUID.class);
        assertThat(publicadorPendentes.publicarPendentes()).isEqualTo(1);
        EventoLancamentoRegistrado evento = (EventoLancamentoRegistrado) new Jackson2JsonMessageConverter()
                .fromMessage(rabbitTemplate.receive(FILA, 5000));
        assertThat(evento.id()).isEqualTo(idOutbox);
    }

    @Test
    void brokerInacessivelNaoMarcaNemPropagaExcecaoDoAdaptador() {
        RabbitTemplate semBroker = new RabbitTemplate(new CachingConnectionFactory("127.0.0.1", 1));
        // Mesmo conversor JSON do template da aplicação. Sem ele, a conversão falha antes da conexão.
        semBroker.setMessageConverter(new Jackson2JsonMessageConverter());
        PublicadorDeEventos adaptador = new RabbitPublicadorDeEventos(semBroker, TopologiaRabbit.EXCHANGE,
                TopologiaRabbit.ROUTING_KEY, Duration.ofSeconds(2));

        assertThatThrownBy(() -> adaptador.publicar(eventoDeTeste()))
                .isInstanceOfSatisfying(FalhaDePublicacaoException.class,
                        falha -> assertThat(falha.interrompeLote()).isTrue());
    }

    @Test
    void mensagemSemRotaVoltaComoFalhaDeUmEventoSemInterromperLote() {
        PublicadorDeEventos semRota = new RabbitPublicadorDeEventos(rabbitTemplate, TopologiaRabbit.EXCHANGE,
                "rota.inexistente", Duration.ofSeconds(5));

        assertThatThrownBy(() -> semRota.publicar(eventoDeTeste()))
                .isInstanceOfSatisfying(FalhaDePublicacaoException.class,
                        falha -> assertThat(falha.interrompeLote()).isFalse());
    }

    @Test
    void eventoSemRotaFicaEmEsperaSemBloquearOProximoEvento() {
        lancamentos.registrar("operador", "chave-primeiro", TipoLancamento.CREDITO, "Venda", 10000, HOJE);
        relogio.ajustar(INICIO.plusSeconds(1));
        lancamentos.registrar("operador", "chave-segundo", TipoLancamento.DEBITO, "Tarifa", 4000, HOJE);
        UUID primeiro = jdbc.queryForObject(
                "SELECT e.id FROM evento_outbox e JOIN lancamento l ON l.id = e.lancamento_id "
                        + "WHERE l.valor_centavos = 10000", UUID.class);

        doThrow(new FalhaDePublicacaoException("Mensagem sem rota", false, null))
                .doCallRealMethod()
                .when(publicadorSpy).publicar(any());

        // Um evento falha e o outro sai no mesmo ciclo.
        assertThat(publicadorPendentes.publicarPendentes()).isEqualTo(1);

        assertThat(jdbc.queryForObject("SELECT publicado_em IS NULL FROM evento_outbox WHERE id = ?",
                Boolean.class, primeiro)).isTrue();
        assertThat(jdbc.queryForObject("SELECT tentativas FROM evento_outbox WHERE id = ?",
                Integer.class, primeiro)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT proxima_tentativa_em > ? FROM evento_outbox WHERE id = ?",
                Boolean.class, Timestamp.from(INICIO), primeiro)).isTrue();

        EventoLancamentoRegistrado segundo = (EventoLancamentoRegistrado) new Jackson2JsonMessageConverter()
                .fromMessage(rabbitTemplate.receive(FILA, 5000));
        assertThat(segundo.valorCentavos()).isEqualTo(4000);

        // Depois da espera, o primeiro é tentado de novo com o mesmo ID.
        relogio.ajustar(INICIO.plusSeconds(6));
        assertThat(publicadorPendentes.publicarPendentes()).isEqualTo(1);
        EventoLancamentoRegistrado reenviado = (EventoLancamentoRegistrado) new Jackson2JsonMessageConverter()
                .fromMessage(rabbitTemplate.receive(FILA, 5000));
        assertThat(reenviado.id()).isEqualTo(primeiro);
    }

    @Test
    void quedaAposConfirmacaoAntesDeMarcarReenviaComOMesmoId() {
        lancamentos.registrar("operador", "chave-queda", TipoLancamento.CREDITO, "Venda", 10000, HOJE);
        UUID idOutbox = jdbc.queryForObject("SELECT id FROM evento_outbox", UUID.class);
        doThrow(new IllegalStateException("queda antes de publicado_em"))
                .doCallRealMethod()
                .when(outboxPublicacao).marcarPublicado(any(), any());

        assertThatThrownBy(() -> publicadorPendentes.publicarPendentes())
                .isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject("SELECT publicado_em IS NULL FROM evento_outbox", Boolean.class)).isTrue();

        assertThat(publicadorPendentes.publicarPendentes()).isEqualTo(1);

        // O broker recebeu duas vezes o mesmo evento. A aplicação única é provada no passo 4.
        Message primeira = rabbitTemplate.receive(FILA, 5000);
        Message segunda = rabbitTemplate.receive(FILA, 5000);
        assertThat(primeira).isNotNull();
        assertThat(segunda).isNotNull();
        assertThat(primeira.getMessageProperties().getMessageId()).isEqualTo(idOutbox.toString());
        assertThat(segunda.getMessageProperties().getMessageId()).isEqualTo(idOutbox.toString());
        assertThat(jdbc.queryForObject("SELECT publicado_em IS NOT NULL FROM evento_outbox", Boolean.class))
                .isTrue();
    }

    private static EventoLancamentoRegistrado eventoDeTeste() {
        return new EventoLancamentoRegistrado(UUID.randomUUID(), 1, UUID.randomUUID(),
                java.time.Instant.parse("2026-12-09T15:00:00Z"), HOJE, TipoLancamento.CREDITO, 100);
    }

    /** Relógio fixo ajustável. Controla a data de negócio e a espera de publicação. */
    static final class RelogioAjustavel extends Clock {

        private volatile Instant instante;

        RelogioAjustavel(Instant instante) {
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
        RelogioAjustavel relogioAjustavel() {
            return new RelogioAjustavel(INICIO);
        }
    }
}
