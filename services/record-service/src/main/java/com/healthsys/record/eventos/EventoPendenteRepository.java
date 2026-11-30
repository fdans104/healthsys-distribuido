package com.healthsys.record.eventos;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;

public interface EventoPendenteRepository extends MongoRepository<EventoPendente, String>, ReservaDeEventos {

    long countByEnviadoEmIsNull();

    long deleteByEnviadoEmBefore(Instant limite);
}
