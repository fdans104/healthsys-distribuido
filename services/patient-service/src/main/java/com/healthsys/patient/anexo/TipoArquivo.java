package com.healthsys.patient.anexo;

import java.util.Arrays;
import java.util.Optional;

/**
 * Formatos aceitos, reconhecidos pelos primeiros bytes do próprio arquivo ("magic bytes").
 * O nome e o Content-Type enviados pelo navegador não são confiáveis: qualquer um pode trocá-los.
 */
public enum TipoArquivo {
    PDF("application/pdf", "pdf", 0x25, 0x50, 0x44, 0x46),
    PNG("image/png", "png", 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A),
    JPEG("image/jpeg", "jpg", 0xFF, 0xD8, 0xFF);

    private final String tipoConteudo;
    private final String extensao;
    private final byte[] assinatura;

    TipoArquivo(String tipoConteudo, String extensao, int... assinatura) {
        this.tipoConteudo = tipoConteudo;
        this.extensao = extensao;
        this.assinatura = new byte[assinatura.length];
        for (int i = 0; i < assinatura.length; i++) {
            this.assinatura[i] = (byte) assinatura[i];
        }
    }

    public static Optional<TipoArquivo> detectar(byte[] conteudo) {
        return Arrays.stream(values())
                .filter(t -> conteudo.length >= t.assinatura.length
                        && Arrays.equals(conteudo, 0, t.assinatura.length, t.assinatura, 0, t.assinatura.length))
                .findFirst();
    }

    public String tipoConteudo() { return tipoConteudo; }
    public String extensao() { return extensao; }
    public boolean imagem() { return this != PDF; }
}
