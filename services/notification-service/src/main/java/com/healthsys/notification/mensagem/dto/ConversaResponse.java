package com.healthsys.notification.mensagem.dto;

import java.time.Instant;

/** Uma linha da caixa de entrada: com quem é a conversa, a última mensagem e quantas não foram lidas. */
public record ConversaResponse(
        Integer usuarioId,
        String nome,
        String perfil,
        String ultimaMensagem,
        Instant ultimaEm,
        boolean ultimaEnviadaPorMim,
        long naoLidas
) {
}
