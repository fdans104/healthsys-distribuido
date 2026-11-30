package com.healthsys.record.auditoria;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Consulta do registro de acessos ao prontuário de um paciente. Só ADMIN (regra em SecurityConfig). */
@RestController
public class AcessoController {

    private final RegistroDeAcessos registro;

    public AcessoController(RegistroDeAcessos registro) {
        this.registro = registro;
    }

    /** Os 200 acessos mais recentes ao prontuário deste paciente (inclusive os bloqueados). */
    @GetMapping("/api/v1/prontuarios/{pacienteId}/acessos")
    public List<AcessoResponse> acessos(@PathVariable Integer pacienteId) {
        return registro.doPaciente(pacienteId);
    }
}
