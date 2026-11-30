package com.healthsys.patient.auditoria;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Uma linha do registro de acessos (tabela "acessos", migração V7). Só é criada, nunca alterada. */
@Entity
@Table(name = "acessos")
public class AcessoAoPaciente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_acesso")
    private Long id;

    @Column(name = "id_paciente", nullable = false, updatable = false)
    private Integer pacienteId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private RecursoAuditado recurso;

    @Column(nullable = false, length = 200, updatable = false)
    private String caminho;

    @Column(name = "usuario_id", updatable = false)
    private Integer usuarioId;

    @Column(name = "usuario_nome", length = 150, updatable = false)
    private String usuarioNome;

    @Column(name = "usuario_perfil", length = 30, updatable = false)
    private String usuarioPerfil;

    @Column(name = "unidade_id", updatable = false)
    private Integer unidadeId;

    @Column(name = "status_http", nullable = false, updatable = false)
    private int status;

    @Column(length = 45, updatable = false)
    private String ip;

    @Column(name = "acessado_em", nullable = false, updatable = false)
    private LocalDateTime acessadoEm;

    protected AcessoAoPaciente() {
        // exigido pelo JPA
    }

    public AcessoAoPaciente(Integer pacienteId, RecursoAuditado recurso, String caminho, Integer usuarioId,
                            String usuarioNome, String usuarioPerfil, Integer unidadeId, int status, String ip,
                            LocalDateTime acessadoEm) {
        this.pacienteId = pacienteId;
        this.recurso = recurso;
        this.caminho = caminho;
        this.usuarioId = usuarioId;
        this.usuarioNome = usuarioNome;
        this.usuarioPerfil = usuarioPerfil;
        this.unidadeId = unidadeId;
        this.status = status;
        this.ip = ip;
        this.acessadoEm = acessadoEm;
    }

    public Long getId() { return id; }
    public Integer getPacienteId() { return pacienteId; }
    public RecursoAuditado getRecurso() { return recurso; }
    public String getCaminho() { return caminho; }
    public Integer getUsuarioId() { return usuarioId; }
    public String getUsuarioNome() { return usuarioNome; }
    public String getUsuarioPerfil() { return usuarioPerfil; }
    public Integer getUnidadeId() { return unidadeId; }
    public int getStatus() { return status; }
    public String getIp() { return ip; }
    public LocalDateTime getAcessadoEm() { return acessadoEm; }
}
