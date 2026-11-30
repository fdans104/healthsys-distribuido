package com.healthsys.auth.profissional;

import com.healthsys.auth.exception.RecursoNaoEncontradoException;
import com.healthsys.auth.usuario.Perfil;
import com.healthsys.auth.usuario.Usuario;
import com.healthsys.auth.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Consulta dos profissionais de saúde ativos (médicos e enfermeiros). */
@Service
public class ProfissionalService {

    private static final Set<Perfil> PROFISSIONAIS = EnumSet.of(Perfil.MEDICO, Perfil.ENFERMEIRO);

    private final UsuarioRepository repository;

    public ProfissionalService(UsuarioRepository repository) {
        this.repository = repository;
    }

    /** Só os da unidade de quem pergunta. Filtros opcionais: perfil e especialidade. */
    @Transactional(readOnly = true)
    public List<ProfissionalResponse> listar(Perfil perfil, String especialidade, int unidadeId) {
        Set<Perfil> perfis = perfil == null ? PROFISSIONAIS : EnumSet.of(perfil);
        if (!PROFISSIONAIS.containsAll(perfis)) {
            return List.of(); // recepção e administradores não são profissionais de saúde
        }
        String filtro = especialidade == null ? "" : especialidade.trim();
        return repository.findByAtivoTrueAndPerfilInOrderByNomeAsc(perfis).stream()
                .filter(u -> u.getUnidadeId() == unidadeId)
                .filter(u -> filtro.isEmpty() || filtro.equalsIgnoreCase(u.getEspecialidade()))
                .map(ProfissionalResponse::de)
                .toList();
    }

    /** Usado por outros serviços para conferir o profissional (ex.: o médico de uma consulta). */
    @Transactional(readOnly = true)
    public ProfissionalResponse buscar(Integer id, int unidadeId) {
        return repository.findById(id)
                .filter(Usuario::isAtivo)
                .filter(u -> u.getUnidadeId() == unidadeId)
                .filter(u -> PROFISSIONAIS.contains(u.getPerfil()))
                .map(ProfissionalResponse::de)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Profissional " + id + " não encontrado ou inativo nesta unidade"));
    }
}
