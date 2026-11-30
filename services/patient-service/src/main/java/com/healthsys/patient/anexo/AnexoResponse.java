package com.healthsys.patient.anexo;

import java.time.LocalDateTime;

/** O que a API mostra de um anexo (o caminho no disco é interno e não sai). */
public record AnexoResponse(
        Long id,
        Integer pacienteId,
        CategoriaAnexo categoria,
        String nomeOriginal,
        String tipoConteudo,
        long tamanhoBytes,
        String enviadoPorNome,
        LocalDateTime enviadoEm
) {
    public static AnexoResponse de(AnexoPaciente a) {
        return new AnexoResponse(a.getId(), a.getPacienteId(), a.getCategoria(), a.getNomeOriginal(),
                a.getTipoConteudo(), a.getTamanhoBytes(), a.getEnviadoPorNome(), a.getEnviadoEm());
    }
}
