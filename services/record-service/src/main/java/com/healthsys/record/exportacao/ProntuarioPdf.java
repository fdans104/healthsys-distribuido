package com.healthsys.record.exportacao;

import com.healthsys.record.paciente.PacienteResumo;
import com.healthsys.record.prontuario.Consulta;
import com.healthsys.record.prontuario.Exame;
import com.healthsys.record.prontuario.Medicamento;
import com.healthsys.record.prontuario.dto.ProntuarioResponse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.healthsys.record.exportacao.DocumentoPdf.DATA;
import static com.healthsys.record.exportacao.DocumentoPdf.DATA_HORA;

/** Monta o prontuário em PDF: consultas, exames e medicamentos, cada um com quem registrou. */
final class ProntuarioPdf {

    private ProntuarioPdf() {
    }

    static byte[] gerar(PacienteResumo paciente, ProntuarioResponse prontuario, String geradoPor,
                        LocalDateTime agora) {
        return DocumentoPdf.gerar("Prontuário eletrônico", geradoPor, agora, pdf -> {
            pdf.campos(List.of(
                    new String[]{"Paciente", paciente.nome()},
                    new String[]{"Número", String.valueOf(paciente.id())}));

            pdf.secao("Consultas");
            pdf.tabela(new float[]{2, 5, 2}, new String[]{"Data", "Registro", "Registrada por"},
                    prontuario.consultas().stream().map(ProntuarioPdf::consulta).toList(),
                    "Nenhuma consulta registrada.");

            pdf.secao("Exames");
            pdf.tabela(new float[]{3, 2, 4, 2}, new String[]{"Exame", "Situação", "Resultado", "Solicitado por"},
                    prontuario.exames().stream().map(ProntuarioPdf::exame).toList(),
                    "Nenhum exame solicitado.");

            pdf.secao("Medicamentos");
            pdf.tabela(new float[]{3, 3, 3, 2}, new String[]{"Medicamento", "Uso", "Situação", "Prescrito por"},
                    prontuario.medicamentos().stream().map(ProntuarioPdf::medicamento).toList(),
                    "Nenhum medicamento prescrito.");
        });
    }

    private static String[] consulta(Consulta c) {
        return new String[]{
                dataHora(c.getData()),
                linhas(rotulado("Motivo", c.getMotivo()), rotulado("Avaliação", c.getAvaliacao()),
                        rotulado("Diagnóstico", c.getDiagnostico()), rotulado("Conduta", c.getConduta())),
                c.getRegistradoPorNome()};
    }

    private static String[] exame(Exame e) {
        return new String[]{
                linhas(e.getNome(), nome(e.getTipo()), rotulado("Obs.", e.getObservacoes())),
                linhas(nome(e.getStatus()), dataHora(e.getSolicitadoEm())),
                linhas(e.getResultado(), data(e.getDataResultado()),
                        rotulado("Por", e.getResultadoRegistradoPorNome())),
                e.getSolicitadoPorNome()};
    }

    private static String[] medicamento(Medicamento m) {
        String periodo = m.getDataInicio() == null ? null : "De " + data(m.getDataInicio())
                + (m.getDataFim() == null ? "" : " a " + data(m.getDataFim()));
        return new String[]{
                linhas(m.getNome(), m.getDosagem(), nome(m.getVia())),
                linhas(m.getFrequencia(), periodo, rotulado("Obs.", m.getObservacoes())),
                linhas(nome(m.getStatus()), rotulado("Motivo", m.getMotivoSuspensao()),
                        rotulado("Suspenso por", m.getSuspensoPorNome())),
                m.getPrescritoPorNome()};
    }

    /** "INTRAVENOSA" vira "Intravenosa". */
    private static String nome(Enum<?> valor) {
        if (valor == null) {
            return null;
        }
        String texto = valor.name().replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }

    private static String rotulado(String rotulo, String valor) {
        return valor == null || valor.isBlank() ? null : rotulo + ": " + valor;
    }

    /** Junta, uma por linha, só as informações preenchidas. */
    private static String linhas(String... partes) {
        return Stream.of(partes)
                .filter(p -> p != null && !p.isBlank())
                .collect(Collectors.joining("\n"));
    }

    private static String data(LocalDate valor) {
        return valor == null ? null : valor.format(DATA);
    }

    private static String dataHora(LocalDateTime valor) {
        return valor == null ? null : valor.format(DATA_HORA);
    }
}
