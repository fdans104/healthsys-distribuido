package com.healthsys.auth.usuario.dto;

import com.healthsys.auth.usuario.Perfil;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Corpo do PUT /api/v1/usuarios/{id}.
 * A senha é opcional: se vier nula, a senha atual é mantida.
 */
public record UsuarioUpdateRequest(
        @NotBlank(message = "nome é obrigatório")
        @Size(max = 150, message = "nome deve ter no máximo 150 caracteres")
        String nome,

        @NotBlank(message = "email é obrigatório")
        @Email(message = "email inválido")
        @Size(max = 150, message = "email deve ter no máximo 150 caracteres")
        String email,

        @Size(min = 8, max = 72, message = "senha deve ter entre 8 e 72 caracteres")
        String senha,

        @NotNull(message = "perfil é obrigatório (ADMIN, RECEPCIONISTA, MEDICO ou ENFERMEIRO)")
        Perfil perfil,

        // Dados do profissional de saúde: obrigatórios conforme o perfil (ver DadosProfissionais).
        @Size(max = 30, message = "registro deve ter no máximo 30 caracteres")
        String registroProfissional,

        String ufRegistro,

        @Size(max = 80, message = "especialidade deve ter no máximo 80 caracteres")
        String especialidade,

        @Size(max = 20, message = "telefone deve ter no máximo 20 caracteres")
        @Pattern(regexp = "^[0-9()+ \\-]*$", message = "telefone inválido")
        String telefone,

        // Unidade onde a pessoa trabalha. Sem valor: no cadastro vale a padrão; na edição, mantém a atual.
        Integer unidadeId
) {
}
