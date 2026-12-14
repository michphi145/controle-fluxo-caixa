package br.com.caixa.saldo.config;

import java.util.UUID;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Configuração do serviço. Hoje só a falha injetada do cenário F4 (plano da primeira fatia). */
@ConfigurationProperties(prefix = "caixa.saldo")
public record PropriedadesSaldo(UUID falhaEventoId) {
}
