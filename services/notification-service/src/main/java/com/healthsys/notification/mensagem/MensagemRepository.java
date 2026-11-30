package com.healthsys.notification.mensagem;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface MensagemRepository extends MongoRepository<Mensagem, String> {
}
