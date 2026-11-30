package com.healthsys.record.auditoria;

import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface AcessoRepository extends MongoRepository<AcessoAoProntuario, String> {

    List<AcessoAoProntuario> findByPacienteIdOrderByAcessadoEmDesc(Integer pacienteId, Pageable limite);
}
