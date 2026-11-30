package com.healthsys.auth.conta;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface TokenUsuarioRepository extends JpaRepository<TokenUsuario, Long> {

    Optional<TokenUsuario> findByTokenHash(String tokenHash);

    /** Ao emitir um link novo, os anteriores do mesmo tipo deixam de valer (só o último e-mail funciona). */
    @Modifying
    @Query("update TokenUsuario t set t.usadoEm = :agora "
            + "where t.usuario.id = :idUsuario and t.tipo = :tipo and t.usadoEm is null")
    int invalidarPendentes(@Param("idUsuario") Integer idUsuario,
                           @Param("tipo") TipoToken tipo,
                           @Param("agora") LocalDateTime agora);
}
