package com.healthsys.patient.exportacao;

import com.healthsys.patient.clinico.ClinicoService;
import com.healthsys.patient.clinico.Profissional;
import com.healthsys.patient.clinico.dto.AlergiaResponse;
import com.healthsys.patient.clinico.dto.AtendimentoResponse;
import com.healthsys.patient.clinico.dto.VacinaResponse;
import com.healthsys.patient.paciente.PacienteService;
import com.healthsys.patient.paciente.dto.PacienteResponse;
import com.healthsys.patient.paciente.dto.PaginaResponse;
import org.springframework.stereotype.Service;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.healthsys.patient.exportacao.DocumentoPdf.DATA;
import static com.healthsys.patient.exportacao.DocumentoPdf.DATA_HORA;

/** Exportações do paciente: a lista em CSV e a ficha em PDF. */
@Service
public class ExportacaoService {

    private static final Set<String> VEEM_DADO_CLINICO = Set.of("MEDICO", "ENFERMEIRO");

    private final PacienteService pacientes;
    private final ClinicoService clinico;

    public ExportacaoService(PacienteService pacientes, ClinicoService clinico) {
        this.pacientes = pacientes;
        this.clinico = clinico;
    }

    /** Busca e escreve um lote por vez: a memória não cresce com o número de pacientes. */
    public void escreverCsv(String busca, OutputStream destino) throws IOException {
        Writer saida = new BufferedWriter(new OutputStreamWriter(destino, StandardCharsets.UTF_8));
        CsvPacientes.cabecalho(saida);
        int pagina = 0;
        PaginaResponse<PacienteResponse> lote;
        do {
            lote = pacientes.loteParaExportacao(busca, pagina++);
            for (PacienteResponse p : lote.conteudo()) {
                CsvPacientes.linha(saida, p);
            }
            saida.flush();
        } while (pagina < lote.totalPaginas());
    }

    /**
     * Ficha em PDF. O cadastro sai para qualquer perfil; alergias, vacinas e atendimentos só entram
     * quando quem pede é médico ou enfermeiro (dado clínico é sigiloso).
     */
    public byte[] fichaPdf(Integer pacienteId, Profissional quem) {
        PacienteResponse p = pacientes.buscarPorId(pacienteId);
        boolean comDadoClinico = quem.perfil() != null && VEEM_DADO_CLINICO.contains(quem.perfil());
        List<AlergiaResponse> alergias = comDadoClinico ? clinico.listarAlergias(pacienteId) : List.of();
        List<VacinaResponse> vacinas = comDadoClinico ? clinico.listarVacinas(pacienteId) : List.of();
        List<AtendimentoResponse> atendimentos = comDadoClinico ? clinico.listarAtendimentos(pacienteId) : List.of();

        return DocumentoPdf.gerar("Ficha do paciente", quem.nome(), LocalDateTime.now(), pdf -> {
            pdf.secao("Dados cadastrais");
            pdf.campos(cadastro(p));
            if (!comDadoClinico) {
                return;
            }
            pdf.secao("Alergias");
            pdf.tabela(new float[]{4, 3, 2}, new String[]{"Alergia", "Registrada por", "Em"},
                    alergias.stream().map(a -> new String[]{a.descricao(), a.registradoPorNome(),
                            a.registradoEm() == null ? null : a.registradoEm().format(DATA_HORA)}).toList(),
                    "Nenhuma alergia registrada.");
            pdf.secao("Vacinas");
            pdf.tabela(new float[]{3, 2, 2, 2, 3},
                    new String[]{"Vacina", "Aplicação", "Dose", "Lote", "Registrada por"},
                    vacinas.stream().map(v -> new String[]{v.nomeVacina(),
                            v.dataAplicacao() == null ? null : v.dataAplicacao().format(DATA),
                            v.dose(), v.lote(), v.registradoPorNome()}).toList(),
                    "Nenhuma vacina registrada.");
            pdf.secao("Atendimentos");
            pdf.tabela(new float[]{2, 2, 5, 2}, new String[]{"Data", "Tipo", "Observações", "Registrado por"},
                    atendimentos.stream().map(a -> new String[]{
                            a.data() == null ? null : a.data().format(DATA_HORA),
                            Rotulos.atendimento(a.tipo()), a.observacoes(), a.registradoPorNome()}).toList(),
                    "Nenhum atendimento registrado.");
        });
    }

    private static List<String[]> cadastro(PacienteResponse p) {
        List<String[]> linhas = new ArrayList<>();
        linhas.add(new String[]{"Nome", p.nome()});
        linhas.add(new String[]{"CPF", formatarCpf(p.cpf())});
        linhas.add(new String[]{"Nascimento", p.dataNascimento() == null ? null
                : p.dataNascimento().format(DATA) + (p.idade() == null ? "" : " (" + p.idade() + " anos)")});
        linhas.add(new String[]{"Sexo", Rotulos.sexo(p.sexo())});
        linhas.add(new String[]{"Telefone", p.telefone()});
        linhas.add(new String[]{"E-mail", p.email()});
        linhas.add(new String[]{"Endereço", p.endereco()});
        linhas.add(new String[]{"Cadastrado em", p.criadoEm() == null ? null : p.criadoEm().format(DATA_HORA)});
        return linhas;
    }

    private static String formatarCpf(String cpf) {
        if (cpf == null || cpf.length() != 11) {
            return cpf;
        }
        return cpf.substring(0, 3) + "." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-" + cpf.substring(9);
    }
}
