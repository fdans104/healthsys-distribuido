package com.healthsys.record.eventos;

import java.time.Instant;
import java.util.Optional;

/** Reserva atômica de eventos, para várias réplicas não enviarem o mesmo (no MongoDB não há SKIP LOCKED). */
public interface ReservaDeEventos {

    /** O evento não enviado mais antigo que ninguém esteja enviando, já marcado como reservado até "ate". */
    Optional<EventoPendente> reservarProximo(Instant agora, Instant ate);
}
