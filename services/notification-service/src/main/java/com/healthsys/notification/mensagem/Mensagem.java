package com.healthsys.notification.mensagem;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Mensagem entre dois profissionais de saúde (RF17), guardada na coleção "mensagens" do banco
 * deste serviço (RNF09). O nome e o perfil de quem envia vêm do token; os de quem recebe, do auth-service
 * (via gRPC): ninguém consegue se passar por outra pessoa nem escrever para quem não é profissional de saúde.
 */
@Document("mensagens")
public class Mensagem {

    @Id
    private String id;

    /** Chave da conversa entre duas pessoas: "menorId-maiorId" (a mesma nos dois sentidos). */
    @Indexed
    private String conversa;

    @Indexed
    private Integer remetenteId;
    private String remetenteNome;
    private String remetentePerfil;

    @Indexed
    private Integer destinatarioId;
    private String destinatarioNome;
    private String destinatarioPerfil;

    private int unidadeId;

    /** Paciente sobre o qual é a conversa (opcional). */
    private Integer pacienteId;
    private String pacienteNome;

    private String texto;
    private Instant enviadaEm;
    /** Quando o destinatário abriu a conversa. Nulo = não lida. */
    private Instant lidaEm;

    protected Mensagem() {
    }

    public Mensagem(String id, Integer remetenteId, String remetenteNome, String remetentePerfil,
                    Integer destinatarioId, String destinatarioNome, String destinatarioPerfil, int unidadeId,
                    Integer pacienteId, String pacienteNome, String texto, Instant enviadaEm) {
        this.id = id;
        this.conversa = chaveDaConversa(remetenteId, destinatarioId);
        this.remetenteId = remetenteId;
        this.remetenteNome = remetenteNome;
        this.remetentePerfil = remetentePerfil;
        this.destinatarioId = destinatarioId;
        this.destinatarioNome = destinatarioNome;
        this.destinatarioPerfil = destinatarioPerfil;
        this.unidadeId = unidadeId;
        this.pacienteId = pacienteId;
        this.pacienteNome = pacienteNome;
        this.texto = texto;
        this.enviadaEm = enviadaEm;
    }

    public static String chaveDaConversa(int umId, int outroId) {
        return Math.min(umId, outroId) + "-" + Math.max(umId, outroId);
    }

    /** Esta mensagem foi enviada por essa pessoa? */
    public boolean enviadaPor(Integer usuarioId) {
        return remetenteId != null && remetenteId.equals(usuarioId);
    }

    public String getId() { return id; }
    public String getConversa() { return conversa; }
    public Integer getRemetenteId() { return remetenteId; }
    public String getRemetenteNome() { return remetenteNome; }
    public String getRemetentePerfil() { return remetentePerfil; }
    public Integer getDestinatarioId() { return destinatarioId; }
    public String getDestinatarioNome() { return destinatarioNome; }
    public String getDestinatarioPerfil() { return destinatarioPerfil; }
    public int getUnidadeId() { return unidadeId; }
    public Integer getPacienteId() { return pacienteId; }
    public String getPacienteNome() { return pacienteNome; }
    public String getTexto() { return texto; }
    public Instant getEnviadaEm() { return enviadaEm; }
    public Instant getLidaEm() { return lidaEm; }
}
