package com.healthsys.triage.agenda;

import com.healthsys.triage.triagem.Profissional;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * Consulta marcada: um paciente, um médico, uma sala e um horário.
 * Os nomes são cópias dos outros serviços, que este não consulta no banco (RNF09).
 */
@Entity
@Table(name = "agendamentos")
public class Agendamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_agendamento")
    private Integer id;

    @Column(name = "id_unidade", nullable = false, updatable = false)
    private Integer unidadeId;

    @Column(name = "id_paciente", nullable = false, updatable = false)
    private Integer pacienteId;

    /** Atualizado só pelo evento PACIENTE_ATUALIZADO (ver AtualizadorDeNomePaciente). */
    @Column(name = "paciente_nome", nullable = false, length = 150, updatable = false)
    private String pacienteNome;

    @Column(name = "id_medico", nullable = false, updatable = false)
    private Integer medicoId;

    @Column(name = "medico_nome", nullable = false, length = 150, updatable = false)
    private String medicoNome;

    @Column(length = 80, updatable = false)
    private String especialidade;

    @Column(nullable = false, length = 20, updatable = false)
    private String sala;

    @Column(nullable = false, updatable = false)
    private LocalDateTime inicio;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fim;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusAgendamento status;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "codigo_checkin", nullable = false, length = 8, updatable = false)
    private String codigoCheckin;

    @Column(name = "checkin_em")
    private LocalDateTime checkinEm;

    @Column(name = "motivo_cancelamento", length = 255)
    private String motivoCancelamento;

    @Column(name = "criado_por_nome", length = 150, updatable = false)
    private String criadoPorNome;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @Column(name = "atualizado_por_nome", length = 150)
    private String atualizadoPorNome;

    @Column(name = "atualizado_em")
    private LocalDateTime atualizadoEm;

    /** RN54: número de edição. Quem salva com um número antigo é recusado. */
    @Version
    private Long versao;

    protected Agendamento() {
        // exigido pelo JPA
    }

    public Agendamento(Integer pacienteId, String pacienteNome, Integer medicoId, String medicoNome,
                       String especialidade, String sala, LocalDateTime inicio, LocalDateTime fim,
                       String codigoCheckin, Profissional quemMarcou, LocalDateTime agora) {
        this.unidadeId = quemMarcou.unidadeId();
        this.pacienteId = pacienteId;
        this.pacienteNome = pacienteNome;
        this.medicoId = medicoId;
        this.medicoNome = medicoNome;
        this.especialidade = especialidade;
        this.sala = sala;
        this.inicio = inicio;
        this.fim = fim;
        this.codigoCheckin = codigoCheckin;
        this.status = StatusAgendamento.AGENDADO;
        this.criadoEm = agora;
        this.criadoPorNome = quemMarcou.nome();
    }

    public void registrarChegada(Profissional quem, LocalDateTime agora) {
        this.checkinEm = agora;
        mudar(StatusAgendamento.PRESENTE, quem.nome(), agora);
    }

    public void concluir(Profissional quem, LocalDateTime agora) {
        mudar(StatusAgendamento.CONCLUIDO, quem.nome(), agora);
    }

    public void cancelar(String motivo, Profissional quem, LocalDateTime agora) {
        this.motivoCancelamento = motivo;
        mudar(StatusAgendamento.CANCELADO, quem.nome(), agora);
    }

    public void marcarFalta(LocalDateTime agora) {
        mudar(StatusAgendamento.FALTOU, "Sistema", agora);
    }

    private void mudar(StatusAgendamento novo, String quem, LocalDateTime agora) {
        this.status = novo;
        this.atualizadoPorNome = quem;
        this.atualizadoEm = agora;
    }

    public Integer getId() { return id; }
    public Integer getPacienteId() { return pacienteId; }
    public String getPacienteNome() { return pacienteNome; }
    public Integer getMedicoId() { return medicoId; }
    public String getMedicoNome() { return medicoNome; }
    public String getEspecialidade() { return especialidade; }
    public String getSala() { return sala; }
    public LocalDateTime getInicio() { return inicio; }
    public LocalDateTime getFim() { return fim; }
    public StatusAgendamento getStatus() { return status; }
    public String getCodigoCheckin() { return codigoCheckin; }
    public LocalDateTime getCheckinEm() { return checkinEm; }
    public String getMotivoCancelamento() { return motivoCancelamento; }
    public String getCriadoPorNome() { return criadoPorNome; }
    public Long getVersao() { return versao; }
    public Integer getUnidadeId() { return unidadeId; }
}
