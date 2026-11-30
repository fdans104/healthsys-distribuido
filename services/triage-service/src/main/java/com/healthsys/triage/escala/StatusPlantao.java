package com.healthsys.triage.escala;

/**
 * PREVISTO -> PRESENTE (entrada) -> CONCLUIDO (saída);
 * PREVISTO -> AUSENTE (15 minutos sem entrada, automático). Quem chega atrasado ainda registra a entrada.
 */
public enum StatusPlantao {
    PREVISTO,
    PRESENTE,
    CONCLUIDO,
    AUSENTE
}
