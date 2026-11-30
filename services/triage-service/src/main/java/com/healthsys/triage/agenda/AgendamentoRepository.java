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
     * Consultas que ocupam o médico, a sala (da unidade) ou o paciente num horário que se sobrepõe a [inicio, fim).
     * Serve para responder com o motivo legível; a garantia de verdade são as constraints do banco.
     */
    @Query("""
            select a from Agendamento a
            where a.status in :status and a.inicio < :fim and a.fim > :inicio
              and (a.medicoId = :medicoId or a.pacienteId = :pacienteId
                   or (a.sala = :sala and a.unidadeId = :unidadeId))
            order by a.inicio
            """)
    List<Agendamento> conflitos(@Param("unidadeId") Integer unidadeId, @Param("medicoId") Integer medicoId,
                                @Param("sala") String sala,
                                @Param("pacienteId") Integer pacienteId, @Param("inicio") LocalDateTime inicio,
                                @Param("fim") LocalDateTime fim,
                                @Param("status") Collection<StatusAgendamento> status);

    /** Calendário: consultas da unidade que aparecem no período [de, ate). */
    List<Agendamento> findByUnidadeIdAndInicioLessThanAndFimGreaterThanOrderByInicioAsc(Integer unidadeId,
                                                                                        LocalDateTime ate,
                                                                                        LocalDateTime de);

    List<Agendamento> findByUnidadeIdAndMedicoIdAndInicioLessThanAndFimGreaterThanOrderByInicioAsc(
            Integer unidadeId, Integer medicoId, LocalDateTime ate, LocalDateTime de);

    /** Relatório: consultas da unidade que começam no período [de, ate). */
    List<Agendamento> findByUnidadeIdAndInicioGreaterThanEqualAndInicioLessThan(Integer unidadeId, LocalDateTime de,
                                                                                LocalDateTime ate);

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
