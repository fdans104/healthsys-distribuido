package com.healthsys.notification.mensagem.dto;

import com.healthsys.notification.mensagem.Mensagem;

import java.time.Instant;

public record MensagemResponse(
        String id,
        Integer remetenteId,
        String remetenteNome,
        String remetentePerfil,
        Integer destinatarioId,
        String destinatarioNome,
        String destinatarioPerfil,
        Integer pacienteId,
        String pacienteNome,
        String texto,
        Instant enviadaEm,
        Instant lidaEm
) {
    public static MensagemResponse de(Mensagem m) {
        return new MensagemResponse(m.getId(), m.getRemetenteId(), m.getRemetenteNome(), m.getRemetentePerfil(),
                m.getDestinatarioId(), m.getDestinatarioNome(), m.getDestinatarioPerfil(), m.getPacienteId(),
                m.getPacienteNome(), m.getTexto(), m.getEnviadaEm(), m.getLidaEm());
    }
}
