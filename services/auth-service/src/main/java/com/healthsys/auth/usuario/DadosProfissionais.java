package com.healthsys.auth.usuario;

import com.healthsys.auth.exception.DadosInvalidosException;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Dados do profissional de saúde, já conferidos e padronizados conforme o perfil:
 * - MEDICO: CRM, UF e especialidade são obrigatórios.
 * - ENFERMEIRO: COREN e UF são obrigatórios; a especialidade é opcional.
 * - Demais perfis: não têm registro em conselho, então os três campos são descartados.
 */
public record DadosProfissionais(String registro, String uf, String especialidade) {

    private static final Set<String> UFS = Set.of("AC", "AL", "AM", "AP", "BA", "CE", "DF", "ES", "GO", "MA", "MG",
            "MS", "MT", "PA", "PB", "PE", "PI", "PR", "RJ", "RN", "RO", "RR", "RS", "SC", "SE", "SP", "TO");

    /** Só números, com um sufixo opcional (ex.: 12345, 123456-ENF). */
    private static final Pattern REGISTRO = Pattern.compile("\\d{3,10}(-[A-Z]{1,3})?");

    private static final DadosProfissionais NENHUM = new DadosProfissionais(null, null, null);

    public static DadosProfissionais para(Perfil perfil, String registro, String uf, String especialidade) {
        String conselho = perfil.conselho();
        if (conselho == null) {
            return NENHUM;
        }
        String numero = normalizarRegistro(registro);
        String estado = uf == null || uf.isBlank() ? null : uf.trim().toUpperCase(Locale.ROOT);
        String area = especialidade == null || especialidade.isBlank()
                ? null : especialidade.trim().replaceAll("\\s+", " ");

        Map<String, String> erros = new LinkedHashMap<>();
        if (numero == null) {
            erros.put("registroProfissional", conselho + " é obrigatório");
        } else if (!REGISTRO.matcher(numero).matches()) {
            erros.put("registroProfissional", conselho + " inválido: informe o número, ex.: 12345");
        }
        if (estado == null) {
            erros.put("ufRegistro", "UF do " + conselho + " é obrigatória");
        } else if (!UFS.contains(estado)) {
            erros.put("ufRegistro", "UF inválida");
        }
        if (area == null && perfil == Perfil.MEDICO) {
            erros.put("especialidade", "especialidade é obrigatória para médicos");
        }
        if (!erros.isEmpty()) {
            throw new DadosInvalidosException(erros);
        }
        return new DadosProfissionais(numero, estado, area);
    }

    /** "crm 12.345" e "12345" são o mesmo registro: padroniza para a unicidade funcionar. */
    private static String normalizarRegistro(String registro) {
        if (registro == null) {
            return null;
        }
        String numero = registro.toUpperCase(Locale.ROOT)
                .replaceAll("[\\s./]", "")
                .replaceFirst("^(CRM|COREN)[-:]?", "");
        return numero.isEmpty() ? null : numero;
    }
}
