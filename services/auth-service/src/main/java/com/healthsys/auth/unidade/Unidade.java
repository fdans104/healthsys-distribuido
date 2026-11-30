package com.healthsys.auth.unidade;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.springframework.security.oauth2.jwt.Jwt;

/** Uma unidade da rede (ex.: Hospital Central, UPA Norte). */
@Entity
@Table(name = "unidades")
public class Unidade {

    /** Unidade dos dados anteriores à multiunidade e de quem não informar outra. */
    public static final int PADRAO = 1;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_unidade")
    private Integer id;

    @Column(nullable = false, unique = true, length = 100)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoUnidade tipo;

    @Column(length = 80)
    private String cidade;

    @Column(nullable = false)
    private boolean ativo = true;

    protected Unidade() {
        // exigido pelo JPA
    }

    public Unidade(String nome, TipoUnidade tipo, String cidade) {
        this.nome = nome;
        this.tipo = tipo;
        this.cidade = cidade;
    }

    /** Unidade de quem está logado (claim "unidadeId"); tokens emitidos antes da multiunidade valem a padrão. */
    public static int doToken(Jwt jwt) {
        Object unidade = jwt == null ? null : jwt.getClaim("unidadeId");
        return unidade instanceof Number numero ? numero.intValue() : PADRAO;
    }

    public void alterar(String nome, TipoUnidade tipo, String cidade, boolean ativo) {
        this.nome = nome;
        this.tipo = tipo;
        this.cidade = cidade;
        this.ativo = ativo;
    }

    public Integer getId() { return id; }
    public String getNome() { return nome; }
    public TipoUnidade getTipo() { return tipo; }
    public String getCidade() { return cidade; }
    public boolean isAtivo() { return ativo; }
}
