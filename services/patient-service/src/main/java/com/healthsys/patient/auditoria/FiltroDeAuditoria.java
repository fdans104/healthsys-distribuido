package com.healthsys.patient.auditoria;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Anota cada leitura de dados de um paciente no registro de acessos.
 *
 * Fica dentro da cadeia do Spring Security, logo depois da leitura do token e ANTES da checagem de perfil
 * (ver SecurityConfig). Assim ele já sabe quem é o usuário e, quando a resposta volta, também sabe se o
 * acesso foi permitido (200) ou bloqueado (403). Não é um @Component de propósito: senão o Spring Boot o
 * registraria uma segunda vez, fora da cadeia de segurança.
 */
public class FiltroDeAuditoria extends OncePerRequestFilter {

    private final RegistroDeAcessos registro;

    public FiltroDeAuditoria(RegistroDeAcessos registro) {
        this.registro = registro;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String caminho = request.getRequestURI().substring(request.getContextPath().length());
        Optional<RecursoAuditado.Acesso> acesso = RecursoAuditado.classificar(request.getMethod(), caminho);
        Jwt jwt = usuarioLogado();
        if (acesso.isEmpty() || jwt == null) {
            chain.doFilter(request, response);
            return;
        }
        int status = 500;
        try {
            chain.doFilter(request, response);
            status = response.getStatus();
        } finally {
            registro.registrar(acesso.get(), caminho, jwt, status, ipDeOrigem(request));
        }
    }

    private static Jwt usuarioLogado() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof Jwt jwt ? jwt : null;
    }

    /** Atrás do gateway, o IP de quem fez o pedido vem no X-Forwarded-For (o primeiro da lista). */
    private static String ipDeOrigem(HttpServletRequest request) {
        String encaminhado = request.getHeader("X-Forwarded-For");
        if (encaminhado != null && !encaminhado.isBlank()) {
            return encaminhado.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
