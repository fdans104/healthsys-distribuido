package com.healthsys.monitoring.sinais;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AlertaRepository extends JpaRepository<Alerta, Integer> {

    /** O alerta mais recente deste tipo neste leito (para não repetir o mesmo aviso a cada leitura). */
    Optional<Alerta> findFirstByUnidadeIdAndLeitoCodigoAndTipoOrderByCriadoEmDesc(Integer unidadeId,
                                                                                  String leitoCodigo, TipoAlerta tipo);

    List<Alerta> findByUnidadeIdAndReconhecidoEmIsNullOrderByCriadoEmDesc(Integer unidadeId);

    List<Alerta> findTop100ByUnidadeIdOrderByCriadoEmDesc(Integer unidadeId);

    long countByUnidadeIdAndLeitoCodigoAndReconhecidoEmIsNull(Integer unidadeId, String leitoCodigo);

    /** Relatório: alertas da unidade criados no período [de, ate). */
    List<Alerta> findByUnidadeIdAndCriadoEmGreaterThanEqualAndCriadoEmLessThan(Integer unidadeId,
                                                                              LocalDateTime de, LocalDateTime ate);

    /** Na alta do leito, os alertas ainda abertos daquele paciente são encerrados. */
    @Modifying
    @Query("update Alerta a set a.reconhecidoEm = :agora, a.reconhecidoPorNome = :motivo "
            + "where a.unidadeId = :unidadeId and a.leitoCodigo = :codigo and a.reconhecidoEm is null")
    int encerrarAtivosDoLeito(@Param("unidadeId") Integer unidadeId, @Param("codigo") String codigo,
                              @Param("agora") LocalDateTime agora,
                              @Param("motivo") String motivo);
}
