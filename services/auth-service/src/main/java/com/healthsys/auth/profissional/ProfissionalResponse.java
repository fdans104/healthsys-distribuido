package com.healthsys.auth.profissional;

import com.healthsys.auth.usuario.Perfil;
import com.healthsys.auth.usuario.Usuario;

/**
 * O que qualquer perfil pode saber de um profissional (a recepção precisa escolher o médico).
 * LGPD, minimização: sem e-mail, sem telefone e sem dados da conta.
 */
public record ProfissionalResponse(Integer id, String nome, Perfil perfil, String registro, String especialidade) {

    public static ProfissionalResponse de(Usuario u) {
        // Ex.: "CRM-CE 12345". Contas antigas, anteriores ao cadastro do registro, ficam sem.
        String registro = u.getRegistroProfissional() == null ? null
                : u.getPerfil().conselho() + "-" + u.getUfRegistro() + " " + u.getRegistroProfissional();
        return new ProfissionalResponse(u.getId(), u.getNome(), u.getPerfil(), registro, u.getEspecialidade());
    }
}
