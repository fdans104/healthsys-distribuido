package com.healthsys.patient.auditoria;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Quais leituras de dados de um paciente entram no registro de acessos, e com que nome.
 * A lista e a busca de pacientes não entram (não abrem um paciente específico); o CSV já sai com CPF mascarado.
 */
public enum RecursoAuditado {

    DADOS_CADASTRAIS("^/api/v1/pacientes/(\\d+)$"),
    FICHA_CLINICA("^/api/v1/pacientes/(\\d+)/(historico|alergias|vacinas|atendimentos)$"),
    FICHA_PDF("^/api/v1/pacientes/(\\d+)/ficha\\.pdf$"),
    FOTO("^/api/v1/pacientes/(\\d+)/foto$"),
    DOCUMENTOS("^/api/v1/pacientes/(\\d+)/anexos(/[^/]+/conteudo)?$");

    private final Pattern caminho;

    RecursoAuditado(String regex) {
        this.caminho = Pattern.compile(regex);
    }

    /** Uma leitura (GET) que abre dados de um paciente: qual recurso e de qual paciente. */
    public record Acesso(RecursoAuditado recurso, int pacienteId) {
    }

    public static Optional<Acesso> classificar(String metodo, String caminho) {
        if (!"GET".equalsIgnoreCase(metodo) || caminho == null) {
            return Optional.empty();
        }
        for (RecursoAuditado recurso : values()) {
            Matcher m = recurso.caminho.matcher(caminho);
            if (m.matches()) {
                try {
                    return Optional.of(new Acesso(recurso, Integer.parseInt(m.group(1))));
                } catch (NumberFormatException e) {
                    return Optional.empty(); // id grande demais: a própria rota responde 400/404
                }
            }
        }
        return Optional.empty();
    }
}
