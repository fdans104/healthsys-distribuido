package com.healthsys.triage.profissional;

/** O pouco que a agenda precisa saber do profissional, lido do auth-service. */
public record ProfissionalResumo(Integer id, String nome, String perfil, String especialidade) {
}
