package com.healthsys.patient.anexo;

import com.healthsys.patient.exception.RecursoNaoEncontradoException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

/**
 * Guarda os arquivos em uma pasta (no Docker, o volume "patient-arquivos"). O nome no disco é um UUID
 * gerado aqui: o nome enviado pelo usuário nunca vira caminho, então não há como gravar fora da pasta.
 */
@Component
public class ArmazenamentoDeArquivos {

    private static final Logger log = LoggerFactory.getLogger(ArmazenamentoDeArquivos.class);

    private final Path raiz;

    public ArmazenamentoDeArquivos(@Value("${app.arquivos.dir}") String pasta) {
        this.raiz = Path.of(pasta).toAbsolutePath().normalize();
    }

    /** Grava o conteúdo e devolve o nome com que ele foi guardado. */
    public String gravar(byte[] conteudo) {
        String nome = UUID.randomUUID().toString();
        try {
            Files.createDirectories(raiz);
            Files.write(resolver(nome), conteudo, StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível gravar o arquivo", e);
        }
        return nome;
    }

    public Resource abrir(String nome) {
        Path arquivo = resolver(nome);
        if (!Files.isRegularFile(arquivo)) {
            throw new RecursoNaoEncontradoException("O arquivo deste anexo não está no armazenamento");
        }
        return new FileSystemResource(arquivo);
    }

    /** Falha ao apagar não interrompe a operação: o arquivo sobra no disco e fica registrado no log. */
    public void apagar(String nome) {
        try {
            Files.deleteIfExists(resolver(nome));
        } catch (IOException e) {
            log.warn("Não foi possível apagar o arquivo {}: {}", nome, e.getMessage());
        }
    }

    private Path resolver(String nome) {
        Path arquivo = raiz.resolve(nome).normalize();
        if (!raiz.equals(arquivo.getParent())) {
            throw new IllegalArgumentException("Nome de arquivo inválido");
        }
        return arquivo;
    }
}
