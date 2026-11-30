package com.healthsys.triage.escala.dto;

import com.healthsys.triage.escala.Plantao;
import com.healthsys.triage.escala.Setor;
import com.healthsys.triage.escala.StatusPlantao;

import java.time.LocalDateTime;

public record PlantaoResponse(
        Integer id,
        Integer profissionalId,
        String profissionalNome,
        String perfil,
        Setor setor,
        LocalDateTime inicio,
        LocalDateTime fim,
        StatusPlantao status,
        LocalDateTime entradaEm,
        LocalDateTime saidaEm,
        String criadoPorNome,
        Long versao
) {
    public static PlantaoResponse de(Plantao p) {
        return new PlantaoResponse(p.getId(), p.getProfissionalId(), p.getProfissionalNome(), p.getPerfil(),
                p.getSetor(), p.getInicio(), p.getFim(), p.getStatus(), p.getEntradaEm(), p.getSaidaEm(),
                p.getCriadoPorNome(), p.getVersao());
    }
}
