package com.healthsys.record.auditoria;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class FiltroDeAuditoriaTest {

    private final RegistroDeAcessos registro = mock(RegistroDeAcessos.class);
    private final FiltroDeAuditoria filtro = new FiltroDeAuditoria(registro);
    private final Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS256")
            .subject("12").claim("nome", "Rita").claim("perfil", "RECEPCIONISTA").claim("unidadeId", 1).build();

    @BeforeEach
    void logar() {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void sair() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void registraOAcessoComOStatusDaResposta() throws Exception {
        MockHttpServletRequest pedido = new MockHttpServletRequest("GET", "/api/v1/prontuarios/7/exames");
        pedido.addHeader("X-Forwarded-For", "10.0.0.5, 172.18.0.2");
        MockHttpServletResponse resposta = new MockHttpServletResponse();
        FilterChain negaAcesso = (req, res) -> ((MockHttpServletResponse) res).setStatus(403);

        filtro.doFilter(pedido, resposta, negaAcesso);

        verify(registro).registrar(eq(new RecursoAuditado.Acesso(RecursoAuditado.PRONTUARIO, 7)),
                eq("/api/v1/prontuarios/7/exames"), eq(jwt), eq(403), eq("10.0.0.5"));
    }

    @Test
    void ignoraRotasQueNaoAbremUmPaciente() throws Exception {
        filtro.doFilter(new MockHttpServletRequest("GET", "/api/v1/prontuarios/relatorio/produtividade"), new MockHttpServletResponse(),
                (req, res) -> { });

        verify(registro, never()).registrar(any(), anyString(), any(), anyInt(), any());
    }

    @Test
    void semUsuarioLogadoNaoRegistra() throws Exception {
        SecurityContextHolder.clearContext();

        filtro.doFilter(new MockHttpServletRequest("GET", "/api/v1/prontuarios/7"), new MockHttpServletResponse(),
                (req, res) -> { });

        verify(registro, never()).registrar(any(), anyString(), any(), anyInt(), any());
    }
}
