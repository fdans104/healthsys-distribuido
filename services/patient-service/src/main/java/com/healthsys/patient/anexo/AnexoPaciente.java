package com.healthsys.patient.anexo;

import com.healthsys.patient.clinico.Profissional;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/** Descrição de um arquivo anexado ao paciente (tabela "anexos_paciente"). Não é editado. */
@Entity
@Table(name = "anexos_paciente")
public class AnexoPaciente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_anexo")
    private Long id;

    @Column(name = "id_paciente", nullable = false, updatable = false)
    private Integer pacienteId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CategoriaAnexo categoria;

    /** Nome para exibir e para o download; nunca é usado como caminho no disco. */
    @Column(name = "nome_original", nullable = false, length = 255)
    private String nomeOriginal;

    @Column(name = "tipo_conteudo", nullable = false, length = 100)
    private String tipoConteudo;

    @Column(name = "tamanho_bytes", nullable = false)
    private long tamanhoBytes;

    /** Nome do arquivo no armazenamento (UUID gerado pelo servidor). */
    @Column(nullable = false, length = 255)
    private String caminho;

    /** Impressão digital do conteúdo, para conferir se o arquivo não foi alterado. */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 64)
    private String sha256;

    @Column(name = "enviado_por_id")
    private Integer enviadoPorId;

    @Column(name = "enviado_por_nome", length = 150)
    private String enviadoPorNome;

    @Column(name = "enviado_em", nullable = false, updatable = false)
    private LocalDateTime enviadoEm;

    protected AnexoPaciente() {
        // exigido pelo JPA
    }

    public AnexoPaciente(Integer pacienteId, CategoriaAnexo categoria, String nomeOriginal, String tipoConteudo,
                         long tamanhoBytes, String caminho, String sha256, Profissional quem) {
        this.pacienteId = pacienteId;
        this.categoria = categoria;
        this.nomeOriginal = nomeOriginal;
        this.tipoConteudo = tipoConteudo;
        this.tamanhoBytes = tamanhoBytes;
        this.caminho = caminho;
        this.sha256 = sha256;
        this.enviadoPorId = quem.id();
        this.enviadoPorNome = quem.nome();
        this.enviadoEm = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Integer getPacienteId() { return pacienteId; }
    public CategoriaAnexo getCategoria() { return categoria; }
    public String getNomeOriginal() { return nomeOriginal; }
    public String getTipoConteudo() { return tipoConteudo; }
    public long getTamanhoBytes() { return tamanhoBytes; }
    public String getCaminho() { return caminho; }
    public String getSha256() { return sha256; }
    public Integer getEnviadoPorId() { return enviadoPorId; }
    public String getEnviadoPorNome() { return enviadoPorNome; }
    public LocalDateTime getEnviadoEm() { return enviadoEm; }
}
