import { useState } from 'react';
import { usuariosApi } from '../api.js';
import { CONSELHO, ESPECIALIDADES, UFS, formatarTelefone } from '../formatos.js';
import Campo from './Campo.jsx';

const PERFIS = [
  { valor: 'RECEPCIONISTA', rotulo: 'Recepcionista' },
  { valor: 'MEDICO', rotulo: 'Médico' },
  { valor: 'ENFERMEIRO', rotulo: 'Enfermeiro' },
  { valor: 'ADMIN', rotulo: 'Administrador' },
];

/** Formulário de cadastro. Se receber "usuario", vira formulário de edição. */
export default function UsuarioForm({ usuario, unidades = [], onSalvo, onCancelar }) {
  const editando = Boolean(usuario);
  const [campos, setCampos] = useState({
    nome: usuario?.nome ?? '',
    email: usuario?.email ?? '',
    senha: '',
    perfil: usuario?.perfil ?? 'MEDICO',
    registroProfissional: usuario?.registroProfissional ?? '',
    ufRegistro: usuario?.ufRegistro ?? '',
    especialidade: usuario?.especialidade ?? '',
    telefone: usuario?.telefone ?? '',
    unidadeId: usuario?.unidadeId ?? 1,
  });
  const conselho = CONSELHO[campos.perfil]; // indefinido para quem não é profissional de saúde
  const [errosCampo, setErrosCampo] = useState({});
  const [erroGeral, setErroGeral] = useState('');
  const [enviando, setEnviando] = useState(false);

  function alterar(e) {
    const { name, value } = e.target;
    setCampos({ ...campos, [name]: name === 'telefone' ? formatarTelefone(value) : value });
  }

  async function enviar(e) {
    e.preventDefault();
    setEnviando(true);
    setErrosCampo({});
    setErroGeral('');

    // Na edição, senha em branco significa "manter a senha atual".
    const dados = {
      ...campos,
      senha: campos.senha === '' && editando ? null : campos.senha,
      unidadeId: Number(campos.unidadeId),
    };

    try {
      const salvo = editando
        ? await usuariosApi.atualizar(usuario.id, dados)
        : await usuariosApi.criar(dados);
      onSalvo(salvo, editando);
    } catch (err) {
      setErrosCampo(err.campos || {});
      setErroGeral(err.message);
    } finally {
      setEnviando(false);
    }
  }

  return (
    <form onSubmit={enviar} noValidate>
      <h2>{editando ? `Editar usuário #${usuario.id}` : 'Novo usuário'}</h2>

      <Campo rotulo="Nome" erro={errosCampo.nome}>
        <input name="nome" value={campos.nome} onChange={alterar} placeholder="Dra. Ana Souza" />
      </Campo>

      <Campo rotulo="E-mail" erro={errosCampo.email}>
        <input name="email" type="email" value={campos.email} onChange={alterar} placeholder="ana@hospital.com" />
      </Campo>

      <Campo
        rotulo={editando ? 'Nova senha (deixe em branco para manter)' : 'Senha'}
        erro={errosCampo.senha}
      >
        <input name="senha" type="password" value={campos.senha} onChange={alterar} placeholder="mínimo 8 caracteres" />
      </Campo>

      <Campo rotulo={editando ? 'Unidade (vale no próximo login)' : 'Unidade'} erro={errosCampo.unidadeId}>
        <select name="unidadeId" value={campos.unidadeId} onChange={alterar}>
          {/* Sem a lista (serviço instável), mantém a unidade atual. */}
          {unidades.length === 0 && <option value={campos.unidadeId}>{usuario?.unidadeNome ?? 'Unidade padrão'}</option>}
          {unidades.filter((u) => u.ativo || u.id === usuario?.unidadeId).map((u) => (
            <option key={u.id} value={u.id}>{u.nome}</option>
          ))}
        </select>
      </Campo>

      <Campo rotulo="Perfil" erro={errosCampo.perfil}>
        <select name="perfil" value={campos.perfil} onChange={alterar}>
          {PERFIS.map((p) => (
            <option key={p.valor} value={p.valor}>{p.rotulo}</option>
          ))}
        </select>
      </Campo>

      {conselho && (
        <>
          <div className="campo-duplo campo-registro">
            <Campo rotulo={`Número do ${conselho}`} erro={errosCampo.registroProfissional}>
              <input name="registroProfissional" value={campos.registroProfissional} onChange={alterar}
                     placeholder="12345" maxLength={30} />
            </Campo>
            <Campo rotulo="UF" erro={errosCampo.ufRegistro}>
              <select name="ufRegistro" value={campos.ufRegistro} onChange={alterar}>
                <option value="">—</option>
                {UFS.map((uf) => <option key={uf} value={uf}>{uf}</option>)}
              </select>
            </Campo>
          </div>
          <Campo rotulo={campos.perfil === 'MEDICO' ? 'Especialidade' : 'Especialidade (opcional)'}
                 erro={errosCampo.especialidade}>
            <input name="especialidade" value={campos.especialidade} onChange={alterar} list="especialidades"
                   placeholder="Cardiologia" maxLength={80} />
          </Campo>
          <datalist id="especialidades">
            {ESPECIALIDADES.map((e) => <option key={e} value={e} />)}
          </datalist>
        </>
      )}

      <Campo rotulo="Telefone (opcional)" erro={errosCampo.telefone}>
        <input name="telefone" type="tel" value={campos.telefone} onChange={alterar} placeholder="(85) 98888-0000" />
      </Campo>

      {erroGeral && <p className="erro-geral">{erroGeral}</p>}

      <div className="acoes">
        <button className="botao" type="submit" disabled={enviando}>
          {enviando ? 'Salvando…' : editando ? 'Salvar alterações' : 'Cadastrar'}
        </button>
        {editando && (
          <button className="botao botao-leve" type="button" onClick={onCancelar}>
            Cancelar
          </button>
        )}
      </div>
    </form>
  );
}
