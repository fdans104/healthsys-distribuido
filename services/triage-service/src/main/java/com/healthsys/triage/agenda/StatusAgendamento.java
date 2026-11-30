package com.healthsys.triage.agenda;

import java.util.EnumSet;
import java.util.Set;

/**
 * Ciclo da consulta:
 * AGENDADO -> PRESENTE (check-in) -> CONCLUIDO (médico);
 * AGENDADO -> FALTOU (15 minutos sem check-in, automático);
 * AGENDADO ou PRESENTE -> CANCELADO (recepção, com motivo).
 */
public enum StatusAgendamento {
    AGENDADO,
    PRESENTE,
    CONCLUIDO,
    FALTOU,
    CANCELADO;

    /** Situações que continuam ocupando médico, sala e paciente (o mesmo filtro das constraints do banco). */
    public static final Set<StatusAgendamento> OCUPAM_HORARIO = EnumSet.of(AGENDADO, PRESENTE, CONCLUIDO);
}
