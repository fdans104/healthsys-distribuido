package com.healthsys.auth.usuario;

import com.healthsys.auth.unidade.Unidade;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/** Mapeia a tabela "usuarios" (criada pelas migrações Flyway em src/main/resources/db/migration). */
@Entity
@Table(name = "usuarios")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // SERIAL no Postgres
    @Column(name = "id_usuario")
    private Integer id;

    @Column(nullable = false, length = 150)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private Perfil perfil;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    /** Hash BCrypt da senha (nunca a senha original). */
    @Column(name = "senha", nullable = false, length = 255)
    private String senhaHash;

    @Column(name = "criado_em", updatable = false)
    private LocalDateTime criadoEm;

    /** A conta só faz login depois que a pessoa confirma o e-mail pelo link enviado. */
    @Column(name = "email_verificado", nullable = false)
    private boolean emailVerificado;

    /** Número do CRM (médico) ou COREN (enfermeiro). */
    @Column(name = "registro_profissional", length = 20)
    private String registroProfissional;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "uf_registro", length = 2)
    private String ufRegistro;

    @Column(length = 80)
    private String especialidade;

    @Column(length = 20)
    private String telefone;

    /** Conta desativada não entra no sistema nem aparece para novos agendamentos. */
    @Column(nullable = false)
    private boolean ativo = true;

    /** Unidade onde a pessoa trabalha. Vai no token e filtra o que ela vê nos outros serviços. */
    @Column(name = "id_unidade", nullable = false)
    private Integer unidadeId = Unidade.PADRAO;

    /** Só leitura: para mostrar o nome da unidade. Quem grava é o campo unidadeId. */
    @ManyToOne
    @JoinColumn(name = "id_unidade", insertable = false, updatable = false)
    private Unidade unidade;

    protected Usuario() {
        // exigido pelo JPA
    }

    public Usuario(String nome, Perfil perfil, String email, String senhaHash) {
        this.nome = nome;
        this.perfil = perfil;
        this.email = email;
        this.senhaHash = senhaHash;
    }

    @PrePersist
    void aoCriar() {
        if (criadoEm == null) {
            criadoEm = LocalDateTime.now();
        }
    }

    public Integer getId() { return id; }
    public String getNome() { return nome; }
    public Perfil getPerfil() { return perfil; }
    public String getEmail() { return email; }
    public String getSenhaHash() { return senhaHash; }
    public LocalDateTime getCriadoEm() { return criadoEm; }
    public boolean isEmailVerificado() { return emailVerificado; }
    public String getRegistroProfissional() { return registroProfissional; }
    public String getUfRegistro() { return ufRegistro; }
    public String getEspecialidade() { return especialidade; }
    public String getTelefone() { return telefone; }
    public boolean isAtivo() { return ativo; }
    public Integer getUnidadeId() { return unidadeId; }
    public String getUnidadeNome() { return unidade == null ? null : unidade.getNome(); }

    public void definirUnidade(Unidade unidade) {
        this.unidade = unidade;
        this.unidadeId = unidade.getId();
    }

    public void setNome(String nome) { this.nome = nome; }
    public void setPerfil(Perfil perfil) { this.perfil = perfil; }
    public void setEmail(String email) { this.email = email; }
    public void setSenhaHash(String senhaHash) { this.senhaHash = senhaHash; }
    public void setEmailVerificado(boolean emailVerificado) { this.emailVerificado = emailVerificado; }
    public void setTelefone(String telefone) { this.telefone = telefone; }
    public void setAtivo(boolean ativo) { this.ativo = ativo; }

    public void definirDadosProfissionais(DadosProfissionais dados) {
        this.registroProfissional = dados.registro();
        this.ufRegistro = dados.uf();
        this.especialidade = dados.especialidade();
    }
}
