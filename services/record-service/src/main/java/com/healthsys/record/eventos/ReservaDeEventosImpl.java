package com.healthsys.record.eventos;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Instant;
import java.util.Optional;

/** findAndModify é atômico: duas réplicas nunca recebem o mesmo documento. */
class ReservaDeEventosImpl implements ReservaDeEventos {

    private final MongoTemplate mongo;

    ReservaDeEventosImpl(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public Optional<EventoPendente> reservarProximo(Instant agora, Instant ate) {
        // "reservadoAte" nulo (ou ausente) ou vencido: uma réplica que caiu no meio não prende o evento.
        Query livres = Query.query(new Criteria().andOperator(
                        Criteria.where("enviadoEm").is(null),
                        new Criteria().orOperator(
                                Criteria.where("reservadoAte").is(null),
                                Criteria.where("reservadoAte").lt(agora))))
                .with(Sort.by(Sort.Direction.ASC, "criadoEm"));
        return Optional.ofNullable(mongo.findAndModify(livres, new Update().set("reservadoAte", ate),
                FindAndModifyOptions.options().returnNew(true), EventoPendente.class));
    }
}
