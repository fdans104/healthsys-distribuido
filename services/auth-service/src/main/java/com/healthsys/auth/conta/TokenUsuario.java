package com.healthsys.auth.conta;

import com.healthsys.auth.usuario.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Token de uso único enviado por e-mail (confirmação de conta ou recuperação de senha).
 * Guarda só o hash SHA-256: o token original existe apenas no link do e-mail.
 */
@Entity
@Table(name = "tokens_usuario")
public class TokenUsuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_token")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoToken tipo;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "expira_em", nullable = false)
    private LocalDateTime expiraEm;

    @Column(name = "usado_em")
    private LocalDateTime usadoEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    protected TokenUsuario() {
        // exigido pelo JPA
    }

    TokenUsuario(Usuario usuario, TipoToken tipo, String tokenHash, LocalDateTime criadoEm, LocalDateTime expiraEm) {
        this.usuario = usuario;
        this.tipo = tipo;
        this.tokenHash = tokenHash;
        this.criadoEm = criadoEm;
        this.expiraEm = expiraEm;
    }

    /** Ainda não foi usado e não expirou. */
    boolean valido(LocalDateTime agora) {
        return usadoEm == null && expiraEm.isAfter(agora);
    }

    void usar(LocalDateTime agora) {
        this.usadoEm = agora;
    }

    public Long getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public TipoToken getTipo() { return tipo; }
    public String getTokenHash() { return tokenHash; }
    public LocalDateTime getExpiraEm() { return expiraEm; }
    public LocalDateTime getUsadoEm() { return usadoEm; }
}
