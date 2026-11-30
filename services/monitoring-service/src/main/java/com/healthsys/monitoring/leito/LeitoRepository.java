package com.healthsys.monitoring.leito;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface LeitoRepository extends JpaRepository<Leito, Integer> {

    List<Leito> findAllByOrderBySetorAscCodigoAsc();

    List<Leito> findByStatusOrderBySetorAscCodigoAsc(StatusLeito status);

    Optional<Leito> findByCodigo(String codigo);

    Optional<Leito> findByPacienteId(Integer pacienteId);

    boolean existsByCodigo(String codigo);

    long countBySetorAndStatus(Setor setor, StatusLeito status);

    /** Corrige a cópia do nome quando o cadastro muda no patient-service (evento PACIENTE_ATUALIZADO). */
    @Modifying
    @Transactional
    @Query(value = "UPDATE leitos SET paciente_nome = :nome WHERE id_paciente = :pacienteId "
            + "AND paciente_nome IS DISTINCT FROM :nome", nativeQuery = true)
    int atualizarNomeDoPaciente(@Param("pacienteId") Integer pacienteId, @Param("nome") String nome);
}
