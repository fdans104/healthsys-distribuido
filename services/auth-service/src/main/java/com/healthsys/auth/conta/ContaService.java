package com.healthsys.auth.conta;

import com.healthsys.auth.exception.TokenInvalidoException;
import com.healthsys.auth.usuario.Usuario;
import com.healthsys.auth.usuario.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Ciclo de vida da conta por e-mail:
 * - Confirmação: toda conta nova recebe um link; só depois de abri-lo a pessoa consegue fazer login.
 * - Recuperação de senha: quem esqueceu a senha recebe um link de uso único para criar outra.
 * Os links levam um token aleatório de 256 bits; no banco fica só o hash SHA-256 dele.
 */
@Service
public class ContaService {

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final UsuarioRepository usuarios;
    private final TokenUsuarioRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final EmailService email;
    private final String urlPublica;
    private final Duration validadeVerificacao;
    private final Duration validadeRecuperacao;

    public ContaService(UsuarioRepository usuarios,
                        TokenUsuarioRepository tokens,
                        PasswordEncoder passwordEncoder,
                        EmailService email,
                        @Value("${healthsys.url-publica}") String urlPublica,
                        @Value("${healthsys.conta.validade-verificacao-horas:24}") long horasVerificacao,
                        @Value("${healthsys.conta.validade-recuperacao-minutos:30}") long minutosRecuperacao) {
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.urlPublica = urlPublica.replaceAll("/+$", "");
        this.validadeVerificacao = Duration.ofHours(horasVerificacao);
        this.validadeRecuperacao = Duration.ofMinutes(minutosRecuperacao);
    }

    /** Envia (ou reenvia) o link de confirmação de e-mail para a conta. */
    @Transactional
    public void enviarConfirmacao(Usuario usuario) {
        String token = emitir(usuario, TipoToken.VERIFICACAO_EMAIL, validadeVerificacao);
        String endereco = usuario.getEmail();
        String nome = usuario.getNome();
        depoisDeGravar(() -> email.enviarConfirmacao(nome, endereco, link("/verificar-email", token)));
    }

    /** Reenvio pedido pela tela de login. Não revela se o e-mail existe: sem conta pendente, nada acontece. */
    @Transactional
    public void reenviarConfirmacao(String emailInformado) {
        usuarios.findByEmail(normalizar(emailInformado))
                .filter(u -> !u.isEmailVerificado())
                .ifPresent(this::enviarConfirmacao);
    }

    /** "Esqueci minha senha". Não revela se o e-mail existe: a resposta da API é sempre a mesma. */
    @Transactional
    public void solicitarRecuperacao(String emailInformado) {
        usuarios.findByEmail(normalizar(emailInformado)).ifPresent(u -> {
            String token = emitir(u, TipoToken.RECUPERACAO_SENHA, validadeRecuperacao);
            String endereco = u.getEmail();
            String nome = u.getNome();
            depoisDeGravar(() -> email.enviarRecuperacao(nome, endereco, link("/redefinir-senha", token),
                    validadeRecuperacao.toMinutes()));
        });
    }

    @Transactional
    public void confirmarEmail(String token) {
        Usuario usuario = consumir(token, TipoToken.VERIFICACAO_EMAIL);
        usuario.setEmailVerificado(true);
    }

    @Transactional
    public void redefinirSenha(String token, String novaSenha) {
        Usuario usuario = consumir(token, TipoToken.RECUPERACAO_SENHA);
        usuario.setSenhaHash(passwordEncoder.encode(novaSenha));
        // Quem abriu o link recebido no e-mail provou que a caixa de entrada é sua.
        usuario.setEmailVerificado(true);
    }

    /**
     * O e-mail só sai depois que a transação confirma (commit), numa thread separada:
     * - não manda link de uma conta ou de um token que acabou não sendo gravado (rollback);
     * - a resposta da API não espera o servidor de e-mail, e a conexão do banco volta ao pool na hora.
     * Falha no envio só fica no log (EmailService); a tela de login oferece o reenvio.
     * Sem transação ativa (ex.: testes), envia na hora.
     */
    private static void depoisDeGravar(Runnable envio) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    ENVIO_DE_EMAILS.execute(envio);
                }
            });
        } else {
            envio.run();
        }
    }

    /** Uma thread só para os e-mails: eles saem na ordem, sem disputar as threads que atendem a API. */
    private static final ExecutorService ENVIO_DE_EMAILS = Executors.newSingleThreadExecutor(tarefa -> {
        Thread t = new Thread(tarefa, "envio-de-emails");
        t.setDaemon(true);
        return t;
    });

    private String emitir(Usuario usuario, TipoToken tipo, Duration validade) {
        LocalDateTime agora = LocalDateTime.now();
        tokens.invalidarPendentes(usuario.getId(), tipo, agora);

        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        tokens.save(new TokenUsuario(usuario, tipo, hash(token), agora, agora.plus(validade)));
        return token;
    }

    /** Confere o token (tipo certo, não usado, não expirado) e o marca como usado. */
    private Usuario consumir(String token, TipoToken tipo) {
        LocalDateTime agora = LocalDateTime.now();
        TokenUsuario registro = tokens.findByTokenHash(hash(token == null ? "" : token.trim()))
                .filter(t -> t.getTipo() == tipo && t.valido(agora))
                .orElseThrow(TokenInvalidoException::new);
        registro.usar(agora);
        return registro.getUsuario();
    }

    private String link(String caminho, String token) {
        // Base64 "URL safe" (A-Z, a-z, 0-9, - e _): o token vai no link sem precisar de codificação.
        return urlPublica + caminho + "?token=" + token;
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível na JVM", e);
        }
    }

    private static String normalizar(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
