package com.healthsys.patient.anexo;

import java.util.Set;

/** Tipo do anexo. Também define quem pode enviar e ver: laudo é dado clínico, só médico e enfermeiro. */
public enum CategoriaAnexo {
    FOTO, DOCUMENTO, LAUDO, TERMO_CONSENTIMENTO;

    private static final Set<String> CLINICOS = Set.of("MEDICO", "ENFERMEIRO");
    private static final Set<String> ATENDIMENTO = Set.of("RECEPCIONISTA", "MEDICO", "ENFERMEIRO");

    public boolean permitidaPara(String perfil) {
        if (perfil == null) {
            return false;
        }
        return this == LAUDO ? CLINICOS.contains(perfil) : ATENDIMENTO.contains(perfil);
    }
}
