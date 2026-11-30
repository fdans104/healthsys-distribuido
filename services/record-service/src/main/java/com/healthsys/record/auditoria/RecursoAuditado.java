package com.healthsys.record.auditoria;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Quais leituras do prontuário entram no registro de acessos (LGPD), e com que nome. */
public enum RecursoAuditado {

    PRONTUARIO("^/api/v1/prontuarios/(\\d+)(/(consultas|exames|medicamentos))?$"),
    PRONTUARIO_PDF("^/api/v1/prontuarios/(\\d+)/prontuario\\.pdf$");

    private final Pattern caminho;

    RecursoAuditado(String regex) {
        this.caminho = Pattern.compile(regex);
    }

    /** Uma leitura (GET) do prontuário de um paciente: qual recurso e de qual paciente. */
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
