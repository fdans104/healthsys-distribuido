package com.healthsys.auth.profissional;

import com.healthsys.auth.unidade.Unidade;
import com.healthsys.auth.usuario.Perfil;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** GET /api/v1/profissionais?perfil=MEDICO&especialidade=Cardiologia (qualquer usuário logado, só da própria unidade). */
@RestController
@RequestMapping("/api/v1/profissionais")
public class ProfissionalController {

    private final ProfissionalService service;

    public ProfissionalController(ProfissionalService service) {
        this.service = service;
    }

    @GetMapping
    public List<ProfissionalResponse> listar(@RequestParam(required = false) Perfil perfil,
                                             @RequestParam(required = false) String especialidade,
                                             @AuthenticationPrincipal Jwt jwt) {
        return service.listar(perfil, especialidade, Unidade.doToken(jwt));
    }

    @GetMapping("/{id}")
    public ProfissionalResponse buscar(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        return service.buscar(id, Unidade.doToken(jwt));
    }
}
