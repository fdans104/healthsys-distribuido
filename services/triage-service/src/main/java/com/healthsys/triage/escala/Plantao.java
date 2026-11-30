package com.healthsys.triage.escala;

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

import java.time.LocalDateTime;

/** Um plantão: um profissional, em um setor de uma unidade, em um horário. */
@Entity
@Table(name = "plantoes")
public class Plantao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_plantao")
    private Integer id;

    @Column(name = "id_unidade", nullable = false, updatable = false)
    private Integer unidadeId;

    @Column(name = "id_profissional", nullable = false, updatable = false)
    private Integer profissionalId;

    @Column(name = "profissional_nome", nullable = false, length = 150, updatable = false)
    private String profissionalNome;

    @Column(nullable = false, length = 20, updatable = false)
    private String perfil;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private Setor setor;

    @Column(nullable = false, updatable = false)
    private LocalDateTime inicio;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fim;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private StatusPlantao status;

    @Column(name = "entrada_em")
    private LocalDateTime entradaEm;

    @Column(name = "saida_em")
    private LocalDateTime saidaEm;

    @Column(name = "criado_por_nome", length = 150, updatable = false)
    private String criadoPorNome;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @Version
    private Long versao;

    protected Plantao() {
        // exigido pelo JPA
    }

    public Plantao(Integer profissionalId, String profissionalNome, String perfil, Setor setor, LocalDateTime inicio,
                   LocalDateTime fim, Profissional quemEscalou, LocalDateTime agora) {
        this.unidadeId = quemEscalou.unidadeId();
        this.profissionalId = profissionalId;
        this.profissionalNome = profissionalNome;
        this.perfil = perfil;
        this.setor = setor;
        this.inicio = inicio;
        this.fim = fim;
        this.status = StatusPlantao.PREVISTO;
        this.criadoPorNome = quemEscalou.nome();
        this.criadoEm = agora;
    }

    public void registrarEntrada(LocalDateTime agora) {
        this.entradaEm = agora;
        this.status = StatusPlantao.PRESENTE;
    }

    public void registrarSaida(LocalDateTime agora) {
        this.saidaEm = agora;
        this.status = StatusPlantao.CONCLUIDO;
    }

    public void marcarAusente() {
        this.status = StatusPlantao.AUSENTE;
    }

    public Integer getId() { return id; }
    public Integer getUnidadeId() { return unidadeId; }
    public Integer getProfissionalId() { return profissionalId; }
    public String getProfissionalNome() { return profissionalNome; }
    public String getPerfil() { return perfil; }
    public Setor getSetor() { return setor; }
    public LocalDateTime getInicio() { return inicio; }
    public LocalDateTime getFim() { return fim; }
    public StatusPlantao getStatus() { return status; }
    public LocalDateTime getEntradaEm() { return entradaEm; }
    public LocalDateTime getSaidaEm() { return saidaEm; }
    public String getCriadoPorNome() { return criadoPorNome; }
    public Long getVersao() { return versao; }
}
