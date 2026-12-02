package com.healthsys.triage.triagem.dto;

import com.healthsys.triage.triagem.ModalidadeTriagem;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corpo do POST /api/v1/triagens: o paciente entra na fila da triagem.
 * modalidade: PRESENCIAL (padrão, o paciente chegou na unidade) ou REMOTA (teletriagem por telefone ou vídeo).
 */
public record AberturaRequest(
        @NotNull(message = "pacienteId é obrigatório")
        Integer pacienteId,

        @NotBlank(message = "queixaPrincipal é obrigatória (o que trouxe o paciente)")
        @Size(max = 500, message = "queixaPrincipal deve ter no máximo 500 caracteres")
        String queixaPrincipal,

        ModalidadeTriagem modalidade
) {
    public AberturaRequest(Integer pacienteId, String queixaPrincipal) {
        this(pacienteId, queixaPrincipal, null);
    }

    /** Sem modalidade (versões antigas da tela e fila offline): presencial. */
    public ModalidadeTriagem modalidadeOuPadrao() {
        return modalidade == null ? ModalidadeTriagem.PRESENCIAL : modalidade;
    }
}
