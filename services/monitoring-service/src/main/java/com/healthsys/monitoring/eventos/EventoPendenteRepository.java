package com.healthsys.monitoring.eventos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

public interface EventoPendenteRepository extends JpaRepository<EventoPendente, Long> {

    /**
     * Reserva até 50 eventos ainda não enviados, os mais antigos primeiro. As linhas ficam travadas até o fim da
     * transação e as outras réplicas as PULAM (SKIP LOCKED): o mesmo evento não sai duas vezes.
     */
    @Query(value = "SELECT * FROM eventos_pendentes WHERE enviado_em IS NULL "
            + "ORDER BY id_evento LIMIT 50 FOR UPDATE SKIP LOCKED", nativeQuery = true)
    List<EventoPendente> reservarPendentes();

    long countByEnviadoEmIsNull();

    @Modifying
    @Transactional
    @Query("delete from EventoPendente e where e.enviadoEm is not null and e.enviadoEm < :limite")
    int apagarEnviadosAntesDe(@Param("limite") Instant limite);
}
