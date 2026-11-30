package com.healthsys.patient.auditoria;

import java.time.LocalDateTime;

/**
 * Uma linha do registro de acessos, como a API devolve. O record-service devolve o mesmo formato,
 * e a tela junta as duas listas (o campo "servico" diz de onde veio).
 */
public record AcessoResponse(
        String id,
        String servico,
        Integer pacienteId,
        String recurso,
        String caminho,
        Integer usuarioId,
        String usuarioNome,
        String usuarioPerfil,
        Integer unidadeId,
        int status,
        boolean negado,
        String ip,
        LocalDateTime acessadoEm
) {
    public static AcessoResponse de(AcessoAoPaciente a) {
        return new AcessoResponse(String.valueOf(a.getId()), "patient-service", a.getPacienteId(),
                a.getRecurso().name(), a.getCaminho(), a.getUsuarioId(), a.getUsuarioNome(), a.getUsuarioPerfil(),
                a.getUnidadeId(), a.getStatus(), a.getStatus() == 403, a.getIp(), a.getAcessadoEm());
    }
}
