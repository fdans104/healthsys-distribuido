package com.healthsys.record.auditoria;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * Uma linha do registro de acessos ao prontuário (coleção "acessos"). Só é criada, nunca alterada.
 * A consulta é sempre "acessos deste paciente, do mais recente para o mais antigo": daí o índice composto.
 */
@Document("acessos")
@CompoundIndex(name = "paciente_data", def = "{'pacienteId': 1, 'acessadoEm': -1}")
public class AcessoAoProntuario {

    @Id
    private String id;

    private Integer pacienteId;
    private RecursoAuditado recurso;
    private String caminho;
    private Integer usuarioId;
    private String usuarioNome;
    private String usuarioPerfil;
    private Integer unidadeId;
    private int status;
    private String ip;
    private LocalDateTime acessadoEm;

    protected AcessoAoProntuario() {
        // exigido pelo Spring Data
    }

    public AcessoAoProntuario(Integer pacienteId, RecursoAuditado recurso, String caminho, Integer usuarioId,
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

    public String getId() { return id; }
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
