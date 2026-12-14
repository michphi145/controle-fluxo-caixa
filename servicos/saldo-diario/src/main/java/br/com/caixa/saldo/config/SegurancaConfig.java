package br.com.caixa.saldo.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Consulta do movimento com HTTP Basic (spec 03). Operador e consulta leem, e somente eles.
 * Qualquer outra rota é recusada, como no serviço de Lançamentos.
 */
@Configuration
@EnableWebSecurity
public class SegurancaConfig {

    @Bean
    SecurityFilterChain cadeia(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .httpBasic(basic -> { })
            .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/api/v1/movimentos-diarios", "/api/v1/movimentos-diarios/**")
                    .hasAnyRole("OPERADOR", "CONSULTA")
                .anyRequest().denyAll());
        return http.build();
    }

    @Bean
    UserDetailsService usuarios(PasswordEncoder codificador,
            @Value("${caixa.seguranca.operador-senha}") String operadorSenha,
            @Value("${caixa.seguranca.consulta-senha}") String consultaSenha) {
        return new InMemoryUserDetailsManager(
                User.withUsername("operador").password(codificador.encode(operadorSenha)).roles("OPERADOR").build(),
                User.withUsername("consulta").password(codificador.encode(consultaSenha)).roles("CONSULTA").build());
    }

    @Bean
    PasswordEncoder codificadorDeSenha() {
        return new BCryptPasswordEncoder();
    }
}
