package com.healthsys.monitoring.leito;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface LeitoRepository extends JpaRepository<Leito, Integer> {

    List<Leito> findByUnidadeIdOrderBySetorAscCodigoAsc(Integer unidadeId);

    List<Leito> findByUnidadeIdAndStatusOrderBySetorAscCodigoAsc(Integer unidadeId, StatusLeito status);

    Optional<Leito> findByUnidadeIdAndCodigo(Integer unidadeId, String codigo);

    /** Em qualquer unidade: um paciente só ocupa um leito na rede. */
    Optional<Leito> findByPacienteId(Integer pacienteId);

    boolean existsByUnidadeIdAndCodigo(Integer unidadeId, String codigo);

    long countByUnidadeIdAndSetorAndStatus(Integer unidadeId, Setor setor, StatusLeito status);

    long countByUnidadeIdAndSetor(Integer unidadeId, Setor setor);

    /** Soma de todas as unidades: usada nas métricas do Grafana. */
    long countBySetorAndStatus(Setor setor, StatusLeito status);

    /** Corrige a cópia do nome quando o cadastro muda no patient-service (evento PACIENTE_ATUALIZADO). */
    @Modifying
    @Transactional
    @Query(value = "UPDATE leitos SET paciente_nome = :nome WHERE id_paciente = :pacienteId "
            + "AND paciente_nome IS DISTINCT FROM :nome", nativeQuery = true)
    int atualizarNomeDoPaciente(@Param("pacienteId") Integer pacienteId, @Param("nome") String nome);
}
