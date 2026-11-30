package com.healthsys.patient.exportacao;

import com.healthsys.patient.clinico.TipoAtendimento;
import com.healthsys.patient.paciente.Sexo;

/** Nomes em português dos valores gravados no banco. */
final class Rotulos {

    private Rotulos() {
    }

    static String sexo(Sexo sexo) {
        if (sexo == null) {
            return "";
        }
        return switch (sexo) {
            case M -> "Masculino";
            case F -> "Feminino";
            case O -> "Outro";
        };
    }

    static String atendimento(TipoAtendimento tipo) {
        if (tipo == null) {
            return "";
        }
        return switch (tipo) {
            case CONSULTA -> "Consulta";
            case RETORNO -> "Retorno";
            case URGENCIA -> "Urgência";
            case EMERGENCIA -> "Emergência";
            case ENFERMAGEM -> "Atendimento de enfermagem";
        };
    }
}
