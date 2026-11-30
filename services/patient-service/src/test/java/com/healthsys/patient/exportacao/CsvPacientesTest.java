package com.healthsys.patient.exportacao;

import com.healthsys.patient.paciente.Sexo;
import com.healthsys.patient.paciente.dto.PacienteResponse;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringWriter;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class CsvPacientesTest {

    @Test
    void cabecalhoComecaComBomParaOExcelMostrarOsAcentos() throws IOException {
        StringWriter saida = new StringWriter();

        CsvPacientes.cabecalho(saida);

        assertThat(saida.toString())
                .startsWith("\uFEFFID;Nome;CPF;")
                .contains("Endereço")
                .endsWith("\r\n");
    }

    @Test
    void linhaMascaraOCpfEProtegeOSeparador() throws IOException {
        StringWriter saida = new StringWriter();
        PacienteResponse paciente = new PacienteResponse(1, "Maria Silva", "52998224725",
                LocalDate.of(1990, 5, 15), 36, Sexo.F, "(85) 98888-0001", null, "Rua A; 10",
                LocalDateTime.of(2026, 11, 1, 9, 5), null, 0L);

        CsvPacientes.linha(saida, paciente);

        assertThat(saida.toString()).isEqualTo("1;Maria Silva;***.982.247-**;15/05/1990;36;Feminino;"
                + "(85) 98888-0001;;\"Rua A; 10\";01/11/2026 09:05\r\n");
    }

    @Test
    void textoComCaraDeFormulaNaoEhExecutadoPelaPlanilha() {
        assertThat(CsvPacientes.campo("=1+1")).isEqualTo("'=1+1");
        assertThat(CsvPacientes.campo("@SOMA(A1)")).isEqualTo("'@SOMA(A1)");
        assertThat(CsvPacientes.campo("Ana \"Bia\"")).isEqualTo("\"Ana \"\"Bia\"\"\"");
    }

    @Test
    void cpfAusenteFicaVazio() {
        assertThat(CsvPacientes.mascararCpf(null)).isEmpty();
    }
}
