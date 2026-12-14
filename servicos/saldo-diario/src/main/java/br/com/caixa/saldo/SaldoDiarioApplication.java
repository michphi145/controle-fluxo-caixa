package br.com.caixa.saldo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SaldoDiarioApplication {

    public static void main(String[] args) {
        SpringApplication.run(SaldoDiarioApplication.class, args);
    }
}
