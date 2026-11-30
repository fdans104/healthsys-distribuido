package com.healthsys.patient.anexo;

import com.healthsys.patient.clinico.Profissional;
import com.healthsys.patient.exception.AcaoNaoPermitidaException;
import com.healthsys.patient.exception.ArquivoInvalidoException;
import com.healthsys.patient.exception.RecursoNaoEncontradoException;
import com.healthsys.patient.paciente.PacienteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Upload e download de anexos: conteúdo conferido, limite de tamanho e quem pode ver o quê. */
class AnexoServiceTest {

    private static final Profissional RECEPCAO = new Profissional(5, "Carla", "RECEPCIONISTA");
    private static final Profissional MEDICO = new Profissional(8, "Dra. Ana", "MEDICO");
    private static final byte[] PDF = "%PDF-1.7 conteudo".getBytes(StandardCharsets.US_ASCII);

    @TempDir
    Path pasta;

    private AnexoRepository repository;
    private PacienteRepository pacientes;
    private AnexoService service;

    @BeforeEach
    void setUp() {
        repository = mock(AnexoRepository.class);
        pacientes = mock(PacienteRepository.class);
        service = new AnexoService(repository, pacientes, new ArmazenamentoDeArquivos(pasta.toString()));
        when(pacientes.existsById(1)).thenReturn(true);
        when(repository.save(any(AnexoPaciente.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static MockMultipartFile arquivo(String nome, byte[] conteudo) {
        return new MockMultipartFile("arquivo", nome, "application/octet-stream", conteudo);
    }

    private long arquivosGravados() throws IOException {
        try (Stream<Path> itens = Files.list(pasta)) {
            return itens.count();
        }
    }

    private static AnexoPaciente anexo(CategoriaAnexo categoria) {
        return new AnexoPaciente(1, categoria, "a.pdf", "application/pdf", 10, "nao-existe", "0".repeat(64), MEDICO);
    }

    @Test
    void gravaComNomeGeradoEUsaOTipoDoConteudo() throws IOException {
        AnexoResponse resposta = service.enviar(1, CategoriaAnexo.DOCUMENTO,
                arquivo("../../etc/exame.exe", PDF), RECEPCAO);

        ArgumentCaptor<AnexoPaciente> salvo = ArgumentCaptor.forClass(AnexoPaciente.class);
        verify(repository).save(salvo.capture());
        assertThat(resposta.nomeOriginal()).isEqualTo("exame.pdf");
        assertThat(resposta.tipoConteudo()).isEqualTo("application/pdf");
        assertThat(resposta.enviadoPorNome()).isEqualTo("Carla");
        assertThat(salvo.getValue().getSha256()).hasSize(64);
        assertThat(Files.readAllBytes(pasta.resolve(salvo.getValue().getCaminho()))).isEqualTo(PDF);
        assertThat(arquivosGravados()).isEqualTo(1);
    }

    @Test
    void recusaArquivoDisfarcadoPelaExtensao() throws IOException {
        byte[] executavel = "MZ programa".getBytes(StandardCharsets.US_ASCII);

        assertThatThrownBy(() -> service.enviar(1, CategoriaAnexo.DOCUMENTO,
                arquivo("foto.png", executavel), RECEPCAO))
                .isInstanceOf(ArquivoInvalidoException.class);
        verify(repository, never()).save(any());
        assertThat(arquivosGravados()).isZero();
    }

    @Test
    void recusaArquivoMaiorQue5MB() {
        byte[] grande = Arrays.copyOf(PDF, (int) AnexoService.TAMANHO_MAXIMO + 1);

        assertThatThrownBy(() -> service.enviar(1, CategoriaAnexo.DOCUMENTO,
                arquivo("grande.pdf", grande), RECEPCAO))
                .isInstanceOf(ArquivoInvalidoException.class)
                .hasMessageContaining("5 MB");
    }

    @Test
    void fotoPrecisaSerImagem() {
        assertThatThrownBy(() -> service.enviar(1, CategoriaAnexo.FOTO, arquivo("foto.pdf", PDF), RECEPCAO))
                .isInstanceOf(ArquivoInvalidoException.class);
    }

    @Test
    void laudoSoPodeSerEnviadoPelaEquipeClinica() {
        assertThatThrownBy(() -> service.enviar(1, CategoriaAnexo.LAUDO, arquivo("laudo.pdf", PDF), RECEPCAO))
                .isInstanceOf(AcaoNaoPermitidaException.class);

        assertThat(service.enviar(1, CategoriaAnexo.LAUDO, arquivo("laudo.pdf", PDF), MEDICO).categoria())
                .isEqualTo(CategoriaAnexo.LAUDO);
    }

    @Test
    void recepcaoNaoVeLaudoNaListaNemBaixa() {
        when(repository.findByPacienteIdOrderByIdDesc(1))
                .thenReturn(List.of(anexo(CategoriaAnexo.LAUDO), anexo(CategoriaAnexo.DOCUMENTO)));
        when(repository.findByIdAndPacienteId(7L, 1)).thenReturn(Optional.of(anexo(CategoriaAnexo.LAUDO)));

        assertThat(service.listar(1, RECEPCAO)).extracting(AnexoResponse::categoria)
                .containsExactly(CategoriaAnexo.DOCUMENTO);
        assertThat(service.listar(1, MEDICO)).hasSize(2);
        assertThatThrownBy(() -> service.conteudo(1, 7L, RECEPCAO)).isInstanceOf(AcaoNaoPermitidaException.class);
    }

    @Test
    void anexoDeOutroPacienteNaoEhEncontrado() {
        when(repository.findByIdAndPacienteId(7L, 2)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.conteudo(2, 7L, MEDICO))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void nomeSeguroTiraPastasECorrigeAExtensao() {
        assertThat(AnexoService.nomeSeguro("C:\\pasta\\exame final.PDF", TipoArquivo.PDF))
                .isEqualTo("exame final.pdf");
        assertThat(AnexoService.nomeSeguro(null, TipoArquivo.JPEG)).isEqualTo("arquivo.jpg");
        assertThat(AnexoService.nomeSeguro("a".repeat(400) + ".png", TipoArquivo.PNG))
                .hasSize(255)
                .endsWith(".png");
    }
}
