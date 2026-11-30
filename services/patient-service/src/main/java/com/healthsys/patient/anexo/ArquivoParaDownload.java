package com.healthsys.patient.anexo;

import org.springframework.core.io.Resource;

/** Conteúdo de um anexo pronto para ser devolvido ao navegador. */
public record ArquivoParaDownload(String nome, String tipoConteudo, long tamanhoBytes, Resource recurso) {
}
