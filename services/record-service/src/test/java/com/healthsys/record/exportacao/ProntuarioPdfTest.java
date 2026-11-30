package com.healthsys.record.exportacao;

import com.healthsys.record.paciente.PacienteResumo;
import com.healthsys.record.prontuario.dto.ProntuarioResponse;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ProntuarioPdfTest {

    @Test
    void geraUmPdfMesmoSemRegistros() {
        byte[] pdf = ProntuarioPdf.gerar(new PacienteResumo(1, "Maria Silva"),
                new ProntuarioResponse(1, List.of(), List.of(), List.of()), "Dra. Ana",
                LocalDateTime.of(2026, 11, 30, 10, 0));

        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }
}
