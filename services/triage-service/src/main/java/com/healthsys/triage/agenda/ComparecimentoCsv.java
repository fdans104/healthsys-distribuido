package com.healthsys.triage.agenda;

import com.healthsys.triage.agenda.dto.ComparecimentoResponse;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * CSV do relatório de comparecimento, para abrir direto no Excel em português:
 * UTF-8 com BOM (acentos corretos), separador ";" e linhas terminadas em CRLF.
 */
final class ComparecimentoCsv {

    private static final String FIM_DE_LINHA = "\r\n";

    private ComparecimentoCsv() {
    }

    static String gerar(List<ComparecimentoResponse> linhas) {
        StringBuilder csv = new StringBuilder("﻿")
                .append("Médico;Especialidade;Agendadas;Presentes;Faltas;Canceladas;Absenteísmo (%)")
                .append(FIM_DE_LINHA);
        for (ComparecimentoResponse l : linhas) {
            csv.append(Stream.of(
                            campo(l.medicoNome()),
                            campo(l.especialidade()),
                            String.valueOf(l.agendadas()),
                            String.valueOf(l.presentes()),
                            String.valueOf(l.faltas()),
                            String.valueOf(l.canceladas()),
                            String.format(Locale.ROOT, "%.1f", l.absenteismo()).replace('.', ','))
                    .collect(Collectors.joining(";")))
                    .append(FIM_DE_LINHA);
        }
        return csv.toString();
    }

    /** Texto começado por =, +, - ou @ viraria fórmula na planilha ("CSV injection"). */
    private static String campo(String valor) {
        if (valor == null || valor.isEmpty()) {
            return "";
        }
        String seguro = "=+-@\t\r".indexOf(valor.charAt(0)) >= 0 ? "'" + valor : valor;
        boolean precisaDeAspas = seguro.indexOf(';') >= 0 || seguro.indexOf('"') >= 0
                || seguro.indexOf('\n') >= 0 || seguro.indexOf('\r') >= 0;
        return precisaDeAspas ? '"' + seguro.replace("\"", "\"\"") + '"' : seguro;
    }
}
