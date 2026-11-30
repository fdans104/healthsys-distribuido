package com.healthsys.patient.paciente.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/** Uma página de resultados, em um formato estável da API (não depende das classes internas do Spring). */
public record PaginaResponse<T>(
        List<T> conteudo,
        int pagina,
        int tamanho,
        long totalElementos,
        int totalPaginas
) {
    public static <E, T> PaginaResponse<T> de(Page<E> page, Function<E, T> conversor) {
        return new PaginaResponse<>(page.getContent().stream().map(conversor).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
