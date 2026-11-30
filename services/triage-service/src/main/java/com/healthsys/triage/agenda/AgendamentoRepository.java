package com.healthsys.triage.agenda;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AgendamentoRepository extends JpaRepository<Agendamento, Integer> {

    Optional<Agendamento> findByCodigoCheckin(String codigoCheckin);

    boolean existsByCodigoCheckin(String codigoCheckin);

    /**
     * Consultas que ocupam o médico, a sala ou o paciente num horário que se sobrepõe a [inicio, fim).
     * Serve para responder com o motivo legível; a garantia de verdade são as constraints do banco.
     */
    @Query("""
            select a from Agendamento a
            where a.status in :status and a.inicio < :fim and a.fim > :inicio
              and (a.medicoId = :medicoId or a.sala = :sala or a.pacienteId = :pacienteId)
            order by a.inicio
            """)
    List<Agendamento> conflitos(@Param("medicoId") Integer medicoId, @Param("sala") String sala,
                                @Param("pacienteId") Integer pacienteId, @Param("inicio") LocalDateTime inicio,
                                @Param("fim") LocalDateTime fim,
                                @Param("status") Collection<StatusAgendamento> status);

    /** Calendário: consultas que aparecem no período [de, ate). */
    List<Agendamento> findByInicioLessThanAndFimGreaterThanOrderByInicioAsc(LocalDateTime ate, LocalDateTime de);

    List<Agendamento> findByMedicoIdAndInicioLessThanAndFimGreaterThanOrderByInicioAsc(Integer medicoId,
                                                                                       LocalDateTime ate,
                                                                                       LocalDateTime de);

    /** Relatório: consultas que começam no período [de, ate). */
    List<Agendamento> findByInicioGreaterThanEqualAndInicioLessThan(LocalDateTime de, LocalDateTime ate);

    /** Quem ainda não chegou e já passou do limite de tolerância. */
    @Query("select a.id from Agendamento a where a.status = :status and a.inicio < :limite")
    List<Integer> idsComInicioAntesDe(@Param("status") StatusAgendamento status,
                                      @Param("limite") LocalDateTime limite);

    /** Corrige a cópia do nome quando o cadastro muda no patient-service (evento PACIENTE_ATUALIZADO). */
    @Modifying
    @Transactional
    @Query(value = "UPDATE agendamentos SET paciente_nome = :nome WHERE id_paciente = :pacienteId "
            + "AND paciente_nome IS DISTINCT FROM :nome", nativeQuery = true)
    int atualizarNomeDoPaciente(@Param("pacienteId") Integer pacienteId, @Param("nome") String nome);
}
