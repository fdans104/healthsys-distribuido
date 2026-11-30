package com.healthsys.patient.clinico;

/**
 * Tipos de atendimento (RF06). Gravados como texto na coluna atendimentos.tipo_atendimento.
 * CONSULTA, RETORNO, URGENCIA e EMERGENCIA são atendimentos médicos; ENFERMAGEM é o atendimento
 * de enfermagem (curativo, administração de medicação, orientação), registrado pelo enfermeiro.
 */
public enum TipoAtendimento {
    CONSULTA,
    RETORNO,
    URGENCIA,
    EMERGENCIA,
    ENFERMAGEM;

    /** Atendimento que só o médico registra. */
    public boolean medico() {
        return this != ENFERMAGEM;
    }
}
