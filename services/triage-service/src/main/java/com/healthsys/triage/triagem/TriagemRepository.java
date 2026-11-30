package com.healthsys.triage.triagem;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

public interface TriagemRepository extends JpaRepository<Triagem, Integer> {

    List<Triagem> findByStatus(StatusTriagem status);

    List<Triagem> findByPacienteIdOrderByAbertaEmDesc(Integer pacienteId);

    /** Usado para não abrir duas triagens ao mesmo tempo para o mesmo paciente. */
    boolean existsByPacienteIdAndStatusIn(Integer pacienteId, Collection<StatusTriagem> status);

    /** Usados nas métricas da fila (Prometheus/Grafana). */
    long countByStatusInAndClassificacaoRisco(Collection<StatusTriagem> status, ClassificacaoRisco risco);

    long countByStatusInAndClassificacaoRiscoIsNull(Collection<StatusTriagem> status);

    /** Corrige a cópia do nome quando o cadastro muda no patient-service (evento PACIENTE_ATUALIZADO). */
    @Modifying
    @Transactional
    @Query(value = "UPDATE triagens SET paciente_nome = :nome WHERE id_paciente = :pacienteId "
            + "AND paciente_nome IS DISTINCT FROM :nome", nativeQuery = true)
    int atualizarNomeDoPaciente(@Param("pacienteId") Integer pacienteId, @Param("nome") String nome);
}
