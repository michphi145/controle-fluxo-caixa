package br.com.caixa.saldo.mensageria;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

/**
 * Confere a política de retentativa do application.yml contra a spec 05: três tentativas,
 * com 5 s após a primeira falha e 15 s após a segunda (multiplicador 3). Não sobe containers.
 */
class PoliticaDeRetentativaTest {

    private static final String RAIZ = "spring.rabbitmq.listener.simple.";

    @Test
    void tresTentativasComEsperaDe5sE15s() {
        Properties propriedades = carregarApplicationYml();

        assertThat(propriedades.getProperty(RAIZ + "retry.enabled")).isEqualTo("true");
        assertThat(propriedades.getProperty(RAIZ + "retry.max-attempts")).isEqualTo("3");
        assertThat(propriedades.getProperty(RAIZ + "retry.initial-interval")).isEqualTo("5s");
        assertThat(propriedades.getProperty(RAIZ + "retry.multiplier")).isEqualTo("3");
        assertThat(propriedades.getProperty(RAIZ + "retry.max-interval")).isEqualTo("15s");
        assertThat(propriedades.getProperty(RAIZ + "default-requeue-rejected")).isEqualTo("false");
    }

    private static Properties carregarApplicationYml() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        Properties propriedades = yaml.getObject();
        assertThat(propriedades).as("application.yml carregado").isNotNull();
        return propriedades;
    }
}
