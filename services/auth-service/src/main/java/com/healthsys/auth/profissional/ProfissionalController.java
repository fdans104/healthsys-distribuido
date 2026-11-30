package com.healthsys.auth.profissional;

import com.healthsys.auth.usuario.Perfil;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** GET /api/v1/profissionais?perfil=MEDICO&especialidade=Cardiologia (qualquer usuário logado). */
@RestController
@RequestMapping("/api/v1/profissionais")
public class ProfissionalController {

    private final ProfissionalService service;

    public ProfissionalController(ProfissionalService service) {
        this.service = service;
    }

    @GetMapping
    public List<ProfissionalResponse> listar(@RequestParam(required = false) Perfil perfil,
                                             @RequestParam(required = false) String especialidade) {
        return service.listar(perfil, especialidade);
    }

    @GetMapping("/{id}")
    public ProfissionalResponse buscar(@PathVariable Integer id) {
        return service.buscar(id);
    }
}
