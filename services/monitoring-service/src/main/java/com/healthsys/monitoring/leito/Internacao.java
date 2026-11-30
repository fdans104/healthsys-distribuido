package com.healthsys.monitoring.leito;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Uma passagem de um paciente por um leito, da internação à alta. O leito guarda só a situação atual;
 * é esta tabela que permite o relatório de ocupação e de tempo médio de internação.
 */
@Entity
@Table(name = "internacoes")
public class Internacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_internacao")
    private Long id;

    @Column(name = "id_unidade", nullable = false, updatable = false)
    private Integer unidadeId;

    @Column(name = "id_leito", nullable = false, updatable = false)
    private Integer leitoId;

    @Column(name = "leito_codigo", nullable = false, length = 20, updatable = false)
    private String leitoCodigo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private Setor setor;

    @Column(name = "id_paciente", nullable = false, updatable = false)
    private Integer pacienteId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime inicio;

    private LocalDateTime fim;

    protected Internacao() {
        // exigido pelo JPA
    }

    public Internacao(Leito leito, Integer pacienteId, LocalDateTime inicio) {
        this.unidadeId = leito.getUnidadeId();
        this.leitoId = leito.getId();
        this.leitoCodigo = leito.getCodigo();
        this.setor = leito.getSetor();
        this.pacienteId = pacienteId;
        this.inicio = inicio;
    }

    public void encerrar(LocalDateTime quando) {
        this.fim = quando;
    }

    public Integer getUnidadeId() { return unidadeId; }
    public Integer getLeitoId() { return leitoId; }
    public Setor getSetor() { return setor; }
    public Integer getPacienteId() { return pacienteId; }
    public LocalDateTime getInicio() { return inicio; }
    public LocalDateTime getFim() { return fim; }
}
