package com.healthsys.triage.escala;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PlantaoRepository extends JpaRepository<Plantao, Integer> {

    /** Calendário: plantões da unidade que aparecem no período [de, ate). */
    List<Plantao> findByUnidadeIdAndInicioLessThanAndFimGreaterThanOrderByInicioAsc(Integer unidadeId,
                                                                                    LocalDateTime ate,
                                                                                    LocalDateTime de);

    /** Relatório: plantões da unidade que começam no período [de, ate). */
    List<Plantao> findByUnidadeIdAndInicioGreaterThanEqualAndInicioLessThan(Integer unidadeId, LocalDateTime de,
                                                                            LocalDateTime ate);

    /** Plantões do profissional que se sobrepõem a [inicio, fim), em qualquer unidade. */
    List<Plantao> findByProfissionalIdAndInicioLessThanAndFimGreaterThan(Integer profissionalId, LocalDateTime fim,
                                                                         LocalDateTime inicio);

    @Query("select p.id from Plantao p where p.status = :status and p.inicio < :limite")
    List<Integer> idsComInicioAntesDe(@Param("status") StatusPlantao status, @Param("limite") LocalDateTime limite);
}
