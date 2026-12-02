package com.healthsys.triage.triagem;

/**
 * Teletriagem: como a triagem é feita.
 * - PRESENCIAL: o paciente está na unidade e a enfermagem mede os sinais vitais.
 * - REMOTA: a enfermagem avalia o paciente por telefone ou vídeo (em casa ou numa unidade sem classificador).
 *   Os sinais vitais são opcionais e, quando informados, foram relatados pelo paciente ou medidos por ele.
 */
public enum ModalidadeTriagem {
    PRESENCIAL,
    REMOTA
}
