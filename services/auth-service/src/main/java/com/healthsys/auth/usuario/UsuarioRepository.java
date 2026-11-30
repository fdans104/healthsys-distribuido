package com.healthsys.auth.usuario;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {

    boolean existsByEmail(String email);

    Optional<Usuario> findByEmail(String email);

    /** Registro já usado no mesmo conselho (perfil) e estado? */
    boolean existsByPerfilAndUfRegistroAndRegistroProfissional(Perfil perfil, String ufRegistro,
                                                               String registroProfissional);

    /** O mesmo, ignorando o próprio usuário (na edição). */
    boolean existsByPerfilAndUfRegistroAndRegistroProfissionalAndIdNot(Perfil perfil, String ufRegistro,
                                                                       String registroProfissional, Integer id);

    List<Usuario> findByAtivoTrueAndPerfilInOrderByNomeAsc(Collection<Perfil> perfis);

    boolean existsByUnidadeId(Integer unidadeId);

    boolean existsByUnidadeIdAndAtivoTrue(Integer unidadeId);
}
