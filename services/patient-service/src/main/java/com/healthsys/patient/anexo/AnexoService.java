package com.healthsys.patient.anexo;

import com.healthsys.patient.clinico.Profissional;
import com.healthsys.patient.exception.AcaoNaoPermitidaException;
import com.healthsys.patient.exception.ArquivoInvalidoException;
import com.healthsys.patient.exception.RecursoNaoEncontradoException;
import com.healthsys.patient.paciente.PacienteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/**
 * Foto e anexos do paciente.
 * - No máximo 5 MB; só PDF, PNG e JPEG, conferidos pelo conteúdo do arquivo.
 * - A foto precisa ser uma imagem. A foto exibida é sempre a enviada por último.
 * - Laudo é dado clínico: só médico e enfermeiro enviam, listam e baixam.
 */
@Service
public class AnexoService {

    static final long TAMANHO_MAXIMO = 5L * 1024 * 1024;
    private static final int TAMANHO_DO_NOME = 255;

    private final AnexoRepository anexos;
    private final PacienteRepository pacientes;
    private final ArmazenamentoDeArquivos armazenamento;

    public AnexoService(AnexoRepository anexos, PacienteRepository pacientes, ArmazenamentoDeArquivos armazenamento) {
        this.anexos = anexos;
        this.pacientes = pacientes;
        this.armazenamento = armazenamento;
    }

    @Transactional
    public AnexoResponse enviar(Integer pacienteId, CategoriaAnexo categoria, MultipartFile arquivo, Profissional quem) {
        exigirPermissao(categoria, quem);
        exigirPaciente(pacienteId);
        if (arquivo == null || arquivo.isEmpty()) {
            throw new ArquivoInvalidoException("Escolha um arquivo.");
        }
        if (arquivo.getSize() > TAMANHO_MAXIMO) {
            throw new ArquivoInvalidoException("O arquivo passa do limite de 5 MB.");
        }
        byte[] conteudo = ler(arquivo);
        TipoArquivo tipo = TipoArquivo.detectar(conteudo)
                .orElseThrow(() -> new ArquivoInvalidoException("Envie um arquivo PDF, PNG ou JPEG."));
        if (categoria == CategoriaAnexo.FOTO && !tipo.imagem()) {
            throw new ArquivoInvalidoException("A foto precisa ser uma imagem PNG ou JPEG.");
        }

        String caminho = armazenamento.gravar(conteudo);
        // Se o registro no banco não for confirmado, o arquivo não fica sobrando no disco.
        aoTerminarTransacao(confirmada -> {
            if (!confirmada) {
                armazenamento.apagar(caminho);
            }
        });
        AnexoPaciente anexo = new AnexoPaciente(pacienteId, categoria,
                nomeSeguro(arquivo.getOriginalFilename(), tipo), tipo.tipoConteudo(), conteudo.length,
                caminho, sha256(conteudo), quem);
        return AnexoResponse.de(anexos.save(anexo));
    }

    /** Os anexos que o perfil pode ver, do mais recente para o mais antigo. */
    @Transactional(readOnly = true)
    public List<AnexoResponse> listar(Integer pacienteId, Profissional quem) {
        exigirPaciente(pacienteId);
        return anexos.findByPacienteIdOrderByIdDesc(pacienteId).stream()
                .filter(a -> a.getCategoria().permitidaPara(quem.perfil()))
                .map(AnexoResponse::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public ArquivoParaDownload conteudo(Integer pacienteId, Long anexoId, Profissional quem) {
        AnexoPaciente anexo = anexos.findByIdAndPacienteId(anexoId, pacienteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Anexo não encontrado para este paciente"));
        exigirPermissao(anexo.getCategoria(), quem);
        return paraDownload(anexo);
    }

    @Transactional(readOnly = true)
    public ArquivoParaDownload foto(Integer pacienteId, Profissional quem) {
        exigirPermissao(CategoriaAnexo.FOTO, quem);
        return anexos.findFirstByPacienteIdAndCategoriaOrderByIdDesc(pacienteId, CategoriaAnexo.FOTO)
                .map(this::paraDownload)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Este paciente não tem foto"));
    }

    /** Laudo faz parte do prontuário: usado para impedir a exclusão do paciente. */
    @Transactional(readOnly = true)
    public boolean possuiLaudo(Integer pacienteId) {
        return anexos.existsByPacienteIdAndCategoria(pacienteId, CategoriaAnexo.LAUDO);
    }

    /** Chamado na exclusão do paciente: os arquivos só são apagados depois que o banco confirma. */
    @Transactional
    public void apagarArquivosAoConfirmarExclusao(Integer pacienteId) {
        List<String> caminhos = anexos.findByPacienteIdOrderByIdDesc(pacienteId).stream()
                .map(AnexoPaciente::getCaminho)
                .toList();
        aoTerminarTransacao(confirmada -> {
            if (confirmada) {
                caminhos.forEach(armazenamento::apagar);
            }
        });
    }

    private ArquivoParaDownload paraDownload(AnexoPaciente anexo) {
        return new ArquivoParaDownload(anexo.getNomeOriginal(), anexo.getTipoConteudo(), anexo.getTamanhoBytes(),
                armazenamento.abrir(anexo.getCaminho()));
    }

    private void exigirPaciente(Integer pacienteId) {
        if (!pacientes.existsById(pacienteId)) {
            throw new RecursoNaoEncontradoException("Paciente " + pacienteId + " não encontrado");
        }
    }

    private static void exigirPermissao(CategoriaAnexo categoria, Profissional quem) {
        if (!categoria.permitidaPara(quem.perfil())) {
            throw new AcaoNaoPermitidaException("Seu perfil não tem acesso a anexos desta categoria.");
        }
    }

    /**
     * Fica só o nome (sem pastas nem caracteres de controle) e a extensão é a do conteúdo real,
     * para um arquivo não chegar ao usuário com cara de outra coisa.
     */
    static String nomeSeguro(String enviado, TipoArquivo tipo) {
        String nome = enviado == null ? "" : enviado.replace('\\', '/');
        nome = nome.substring(nome.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}\"<>:|?*]", "").trim();
        int ponto = nome.lastIndexOf('.');
        String base = ponto >= 0 ? nome.substring(0, ponto) : nome;
        base = base.isBlank() ? "arquivo" : base;
        int limite = TAMANHO_DO_NOME - tipo.extensao().length() - 1;
        if (base.length() > limite) {
            base = base.substring(0, limite);
        }
        return base + "." + tipo.extensao();
    }

    private static byte[] ler(MultipartFile arquivo) {
        try {
            return arquivo.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível ler o arquivo enviado", e);
        }
    }

    private static String sha256(byte[] conteudo) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(conteudo));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private interface AoTerminar {
        void executar(boolean confirmada);
    }

    private static void aoTerminarTransacao(AoTerminar acao) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return; // testes de unidade, sem transação
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                acao.executar(status == STATUS_COMMITTED);
            }
        });
    }
}
