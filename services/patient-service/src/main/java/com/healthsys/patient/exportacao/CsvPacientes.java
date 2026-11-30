package com.healthsys.patient.exportacao;

import com.healthsys.patient.paciente.dto.PacienteResponse;

import java.io.IOException;
import java.io.Writer;
import java.time.format.DateTimeFormatter;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Formato do CSV de pacientes, pensado para abrir direto no Excel em português:
 * UTF-8 com BOM (acentos corretos), separador ";" e linhas terminadas em CRLF.
 * O CPF sai mascarado (LGPD: a planilha não precisa do número completo).
 */
final class CsvPacientes {

    private static final char BOM = '\uFEFF';
    private static final String FIM_DE_LINHA = "\r\n";
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private CsvPacientes() {
    }

    static void cabecalho(Writer saida) throws IOException {
        saida.write(BOM);
        saida.write("ID;Nome;CPF;Nascimento;Idade;Sexo;Telefone;E-mail;Endereço;Cadastrado em" + FIM_DE_LINHA);
    }

    static void linha(Writer saida, PacienteResponse p) throws IOException {
        saida.write(Stream.of(
                        texto(p.id()),
                        p.nome(),
                        mascararCpf(p.cpf()),
                        p.dataNascimento() == null ? "" : p.dataNascimento().format(DATA),
                        texto(p.idade()),
                        Rotulos.sexo(p.sexo()),
                        p.telefone(),
                        p.email(),
                        p.endereco(),
                        p.criadoEm() == null ? "" : p.criadoEm().format(DATA_HORA))
                .map(CsvPacientes::campo)
                .collect(Collectors.joining(";")));
        saida.write(FIM_DE_LINHA);
    }

    /** 52998224725 vira ***.982.247-** */
    static String mascararCpf(String cpf) {
        if (cpf == null || cpf.length() != 11) {
            return "";
        }
        return "***." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-**";
    }

    /**
     * Um campo do CSV. Texto começado por =, +, - ou @ seria executado como fórmula pela planilha
     * ("CSV injection"), então ganha um apóstrofo. Campo com ; aspas ou quebra de linha vai entre aspas.
     */
    static String campo(String valor) {
        if (valor == null || valor.isEmpty()) {
            return "";
        }
        String seguro = "=+-@\t\r".indexOf(valor.charAt(0)) >= 0 ? "'" + valor : valor;
        boolean precisaDeAspas = seguro.indexOf(';') >= 0 || seguro.indexOf('"') >= 0
                || seguro.indexOf('\n') >= 0 || seguro.indexOf('\r') >= 0;
        return precisaDeAspas ? '"' + seguro.replace("\"", "\"\"") + '"' : seguro;
    }

    private static String texto(Object valor) {
        return valor == null ? "" : valor.toString();
    }
}
