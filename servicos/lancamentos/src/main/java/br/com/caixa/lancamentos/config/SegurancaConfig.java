package br.com.caixa.lancamentos.config;

import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@Profile("!publicador")
@EnableWebSecurity
public class SegurancaConfig {

    @Bean
    SecurityFilterChain cadeiaDeSeguranca(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .httpBasic(Customizer.withDefaults())
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(autorizacao -> autorizacao
                        .requestMatchers(HttpMethod.POST, "/api/v1/lancamentos").hasRole("OPERADOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/lancamentos").hasAnyRole("OPERADOR", "CONSULTA")
                        .requestMatchers(HttpMethod.GET, "/api/v1/lancamentos/exportacao.csv").hasAnyRole("OPERADOR", "CONSULTA")
                        .anyRequest().denyAll());
        return http.build();
    }

    @Bean
    PasswordEncoder codificadorDeSenha() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService contasLocais(PasswordEncoder codificador,
            @Value("${caixa.seguranca.operador-senha}") String senhaOperador,
            @Value("${caixa.seguranca.consulta-senha}") String senhaConsulta) {
        return new InMemoryUserDetailsManager(
                User.withUsername("operador").password(codificador.encode(senhaOperador)).roles("OPERADOR").build(),
                User.withUsername("consulta").password(codificador.encode(senhaConsulta)).roles("CONSULTA").build());
    }
}
