package com.healthsys.triage.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Regras de acesso da triagem (RN37, RN41), pensadas como num pronto-atendimento:
 * - Abrir a triagem quando o paciente chega: RECEPCIONISTA e ENFERMEIRO.
 * - Avaliar (sintomas, sinais vitais e classificação de risco): ENFERMEIRO.
 * - Mudar o status: RECEPCIONISTA, ENFERMEIRO e MEDICO; o TriagemService decide quem pode cada mudança.
 * - Consultar a fila: RECEPCIONISTA, ENFERMEIRO e MEDICO. O administrador não acessa dados clínicos.
 * - Relatório agregado (volume e espera, sem pacientes): ADMIN e MEDICO.
 *
 * Agenda:
 * - Marcar, cancelar e fazer check-in: RECEPCIONISTA.
 * - Ver o calendário: RECEPCIONISTA e MEDICO (o AgendaService mostra ao médico só as dele).
 * - Concluir a consulta: MEDICO.
 * - Relatório de comparecimento (sem nomes de pacientes): ADMIN e MEDICO.
 *
 * Escala de plantão:
 * - Ver: todos. Escalar e remover: ADMIN. Entrada e saída: o próprio MEDICO ou ENFERMEIRO.
 * - Relatório de plantões e presença: ADMIN.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, ErrosSegurancaHandler erros) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll()
                        .requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/error").permitAll()
                        // Relatório agregado, sem pacientes: precisa vir antes de "/api/v1/triagens/*".
                        .requestMatchers(HttpMethod.GET, "/api/v1/triagens/relatorio").hasAnyRole("ADMIN", "MEDICO")
                        .requestMatchers(HttpMethod.POST, "/api/v1/triagens").hasAnyRole("RECEPCIONISTA", "ENFERMEIRO")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/triagens/*/avaliacao").hasRole("ENFERMEIRO")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/triagens/*/status").hasAnyRole("RECEPCIONISTA", "ENFERMEIRO", "MEDICO")
                        .requestMatchers(HttpMethod.GET, "/api/v1/triagens", "/api/v1/triagens/*").hasAnyRole("RECEPCIONISTA", "ENFERMEIRO", "MEDICO")
                        // Qualquer outra rota de triagem não prevista acima fica bloqueada.
                        .requestMatchers("/api/v1/triagens", "/api/v1/triagens/**").denyAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/agenda/consultas").hasRole("RECEPCIONISTA")
                        .requestMatchers(HttpMethod.GET, "/api/v1/agenda/consultas").hasAnyRole("RECEPCIONISTA", "MEDICO")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/agenda/consultas/checkin",
                                "/api/v1/agenda/consultas/*/cancelar").hasRole("RECEPCIONISTA")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/agenda/consultas/*/concluir").hasRole("MEDICO")
                        .requestMatchers(HttpMethod.GET, "/api/v1/agenda/relatorios/comparecimento",
                                "/api/v1/agenda/relatorios/comparecimento.csv").hasAnyRole("ADMIN", "MEDICO")
                        // Escala de plantão: todos veem; o administrador escala; a presença é do próprio profissional.
                        .requestMatchers(HttpMethod.GET, "/api/v1/agenda/plantoes")
                                .hasAnyRole("ADMIN", "RECEPCIONISTA", "MEDICO", "ENFERMEIRO")
                        .requestMatchers(HttpMethod.POST, "/api/v1/agenda/plantoes").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/agenda/plantoes/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/agenda/plantoes/*/entrada",
                                "/api/v1/agenda/plantoes/*/saida").hasAnyRole("MEDICO", "ENFERMEIRO")
                        .requestMatchers(HttpMethod.GET, "/api/v1/agenda/relatorios/plantoes").hasRole("ADMIN")
                        .requestMatchers("/api/v1/agenda/**").denyAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(conversorPerfil()))
                        .authenticationEntryPoint(erros)
                        .accessDeniedHandler(erros))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(erros)
                        .accessDeniedHandler(erros));
        return http.build();
    }

    /** Converte o claim "perfil" do token (ex.: "MEDICO") na autoridade ROLE_MEDICO. */
    static JwtAuthenticationConverter conversorPerfil() {
        JwtGrantedAuthoritiesConverter autoridades = new JwtGrantedAuthoritiesConverter();
        autoridades.setAuthoritiesClaimName("perfil");
        autoridades.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(autoridades);
        return conversor;
    }
}
