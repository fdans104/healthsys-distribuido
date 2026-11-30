package com.healthsys.auth.conta;

import com.healthsys.auth.exception.TokenInvalidoException;
import com.healthsys.auth.usuario.Perfil;
import com.healthsys.auth.usuario.Usuario;
import com.healthsys.auth.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ContaServiceTest {

    private UsuarioRepository usuarios;
    private TokenUsuarioRepository tokens;
    private EmailService email;
    private PasswordEncoder encoder;
    private ContaService service;
    private Usuario ana;

    @BeforeEach
    void setUp() {
        usuarios = mock(UsuarioRepository.class);
        tokens = mock(TokenUsuarioRepository.class);
        email = mock(EmailService.class);
        encoder = new BCryptPasswordEncoder();
        service = new ContaService(usuarios, tokens, encoder, email, "http://localhost:3000/", 24, 30);
        when(tokens.save(any(TokenUsuario.class))).thenAnswer(inv -> inv.getArgument(0));

        ana = new Usuario("Dra. Ana", Perfil.MEDICO, "ana@hospital.com", encoder.encode("senhaAntiga123"));
        ReflectionTestUtils.setField(ana, "id", 7);
        when(usuarios.findByEmail("ana@hospital.com")).thenReturn(Optional.of(ana));
        when(usuarios.findByEmail("ninguem@hospital.com")).thenReturn(Optional.empty());
    }

    /** Pede a recuperação e devolve o token que foi no link do e-mail. */
    private String pedirRecuperacao() {
        service.solicitarRecuperacao(" Ana@Hospital.COM ");
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(email).enviarRecuperacao(eq("Dra. Ana"), eq("ana@hospital.com"), link.capture(), anyLong());
        assertThat(link.getValue()).startsWith("http://localhost:3000/redefinir-senha?token=");
        return link.getValue().substring(link.getValue().indexOf("token=") + "token=".length());
    }

    /** Faz o repositório devolver o token que acabou de ser salvo, como o banco faria. */
    private TokenUsuario tokenSalvo(String token) {
        ArgumentCaptor<TokenUsuario> salvo = ArgumentCaptor.forClass(TokenUsuario.class);
        verify(tokens).save(salvo.capture());
        when(tokens.findByTokenHash(ContaService.hash(token))).thenReturn(Optional.of(salvo.getValue()));
        return salvo.getValue();
    }

    @Test
    void recuperacaoGravaSoOHashDoToken() {
        String token = pedirRecuperacao();
        TokenUsuario salvo = tokenSalvo(token);

        assertThat(token).hasSizeGreaterThanOrEqualTo(43); // 32 bytes aleatórios em Base64
        assertThat(salvo.getTokenHash()).isNotEqualTo(token).hasSize(64);
        assertThat(salvo.getTipo()).isEqualTo(TipoToken.RECUPERACAO_SENHA);
        assertThat(salvo.getExpiraEm()).isBefore(LocalDateTime.now().plusMinutes(31));
        verify(tokens).invalidarPendentes(eq(7), eq(TipoToken.RECUPERACAO_SENHA), any());
    }

    @Test
    void emailDesconhecidoNaoEnviaNadaENaoDaErro() {
        service.solicitarRecuperacao("ninguem@hospital.com");

        verify(email, never()).enviarRecuperacao(anyString(), anyString(), anyString(), anyLong());
        verify(tokens, never()).save(any());
    }

    @Test
    void redefinirTrocaASenhaEConfirmaOEmail() {
        String token = pedirRecuperacao();
        TokenUsuario salvo = tokenSalvo(token);

        service.redefinirSenha(token, "senhaNova456");

        assertThat(encoder.matches("senhaNova456", ana.getSenhaHash())).isTrue();
        assertThat(ana.isEmailVerificado()).isTrue();
        assertThat(salvo.getUsadoEm()).isNotNull();
    }

    @Test
    void tokenSoPodeSerUsadoUmaVez() {
        String token = pedirRecuperacao();
        tokenSalvo(token);
        service.redefinirSenha(token, "senhaNova456");

        assertThatThrownBy(() -> service.redefinirSenha(token, "outraSenha789"))
                .isInstanceOf(TokenInvalidoException.class);
    }

    @Test
    void tokenExpiradoEhRecusado() {
        String token = pedirRecuperacao();
        TokenUsuario salvo = tokenSalvo(token);
        ReflectionTestUtils.setField(salvo, "expiraEm", LocalDateTime.now().minusMinutes(1));

        assertThatThrownBy(() -> service.redefinirSenha(token, "senhaNova456"))
                .isInstanceOf(TokenInvalidoException.class);
        assertThat(encoder.matches("senhaAntiga123", ana.getSenhaHash())).isTrue();
    }

    @Test
    void tokenDeRecuperacaoNaoServeParaConfirmarEmail() {
        String token = pedirRecuperacao();
        tokenSalvo(token);

        assertThatThrownBy(() -> service.confirmarEmail(token)).isInstanceOf(TokenInvalidoException.class);
    }

    @Test
    void tokenInventadoEhRecusado() {
        when(tokens.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.confirmarEmail("nao-existe")).isInstanceOf(TokenInvalidoException.class);
        assertThatThrownBy(() -> service.confirmarEmail(null)).isInstanceOf(TokenInvalidoException.class);
    }

    @Test
    void confirmacaoDeEmailAtivaAConta() {
        service.enviarConfirmacao(ana);
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(email).enviarConfirmacao(eq("Dra. Ana"), eq("ana@hospital.com"), link.capture());
        assertThat(link.getValue()).startsWith("http://localhost:3000/verificar-email?token=");
        String token = link.getValue().substring(link.getValue().indexOf("token=") + "token=".length());
        tokenSalvo(token);

        service.confirmarEmail(token);

        assertThat(ana.isEmailVerificado()).isTrue();
    }

    @Test
    void reenvioSoAconteceParaContaPendente() {
        ana.setEmailVerificado(true);

        service.reenviarConfirmacao("ana@hospital.com");

        verify(email, never()).enviarConfirmacao(anyString(), anyString(), anyString());
    }

    @Test
    void escapaHtmlNoNome() {
        assertThat(EmailService.escapar("<b>Ana</b> & \"Cia\"")).isEqualTo("&lt;b&gt;Ana&lt;/b&gt; &amp; &quot;Cia&quot;");
    }
}
