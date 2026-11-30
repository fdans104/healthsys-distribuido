package com.healthsys.monitoring.leito;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface InternacaoRepository extends JpaRepository<Internacao, Long> {

    Optional<Internacao> findFirstByLeitoIdAndFimIsNull(Integer leitoId);

    /** Internações da unidade que tocam o período [de, ate), inclusive as que ainda estão abertas. */
    @Query("select i from Internacao i where i.unidadeId = :unidadeId and i.inicio < :ate "
            + "and (i.fim is null or i.fim > :de)")
    List<Internacao> noPeriodo(@Param("unidadeId") Integer unidadeId, @Param("de") LocalDateTime de,
                               @Param("ate") LocalDateTime ate);
}
