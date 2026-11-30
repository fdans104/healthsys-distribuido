import { useState } from 'react';
import { unidadesApi } from '../api.js';
import { ROTULO_TIPO_UNIDADE } from '../formatos.js';
import Campo from './Campo.jsx';

const VAZIO = { nome: '', tipo: 'UPA', cidade: '', ativo: true };

/** CRUD das unidades da rede (somente ADMIN). */
export default function UnidadesCartao({ unidades, onMudou, onErro }) {
  const [campos, setCampos] = useState(VAZIO);
  const [editando, setEditando] = useState(null);
  const [errosCampo, setErrosCampo] = useState({});
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);

  function alterar(e) {
    const { name, value, type, checked } = e.target;
    setCampos({ ...campos, [name]: type === 'checkbox' ? checked : value });
  }

  function limpar() {
    setCampos(VAZIO);
    setEditando(null);
    setErrosCampo({});
    setErro('');
  }

  function editar(u) {
    limpar();
    setEditando(u);
    setCampos({ nome: u.nome, tipo: u.tipo, cidade: u.cidade ?? '', ativo: u.ativo });
  }

  async function enviar(e) {
    e.preventDefault();
    setEnviando(true);
    setErrosCampo({});
    setErro('');
    try {
      const salva = editando ? await unidadesApi.atualizar(editando.id, campos) : await unidadesApi.criar(campos);
      limpar();
      await onMudou(`Unidade ${salva.nome} ${editando ? 'atualizada' : 'cadastrada'}.`);
    } catch (err) {
      setErrosCampo(err.campos || {});
      setErro(err.message);
    } finally {
      setEnviando(false);
    }
  }

  async function excluir(u) {
    if (!window.confirm(`Excluir a unidade ${u.nome}?`)) return;
    try {
      await unidadesApi.remover(u.id);
      if (editando?.id === u.id) limpar();
      await onMudou(`Unidade ${u.nome} excluída.`);
    } catch (e) {
      onErro(e.message);
    }
  }

  return (
    <section className="cartao">
      <h2>Unidades da rede</h2>
      <p className="linha-secundaria">
        O paciente é único na rede. Triagem, leitos, agenda, escala e avisos são separados por unidade.
      </p>
      <div className="tabela-rolagem">
        <table className="tabela">
          <thead>
            <tr><th>Unidade</th><th>Tipo</th><th>Cidade</th><th aria-label="Ações"></th></tr>
          </thead>
          <tbody>
            {unidades.map((u) => (
              <tr key={u.id} className={u.ativo ? undefined : 'registro-apagado'}>
                <td>{u.nome}{!u.ativo && <span className="etiqueta etiqueta-inativo">Inativa</span>}</td>
                <td>{ROTULO_TIPO_UNIDADE[u.tipo] ?? u.tipo}</td>
                <td>{u.cidade ?? '—'}</td>
                <td>
                  <div className="acoes-linha">
                    <button className="botao botao-leve" onClick={() => editar(u)}>Editar</button>
                    {u.id !== 1 && <button className="botao botao-perigo" onClick={() => excluir(u)}>Excluir</button>}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <form onSubmit={enviar} noValidate className="form-inline">
        <h3 className="subtitulo-aba">{editando ? `Editar ${editando.nome}` : 'Nova unidade'}</h3>
        <div className="campo-duplo">
          <Campo rotulo="Nome da unidade" erro={errosCampo.nome}>
            <input name="nome" value={campos.nome} onChange={alterar} maxLength={100} placeholder="UPA Sul" />
          </Campo>
          <Campo rotulo="Tipo" erro={errosCampo.tipo}>
            <select name="tipo" value={campos.tipo} onChange={alterar}>
              {Object.entries(ROTULO_TIPO_UNIDADE).map(([v, r]) => <option key={v} value={v}>{r}</option>)}
            </select>
          </Campo>
        </div>
        <Campo rotulo="Cidade (opcional)" erro={errosCampo.cidade}>
          <input name="cidade" value={campos.cidade} onChange={alterar} maxLength={80} />
        </Campo>
        {editando && editando.id !== 1 && (
          <label className="agenda-opcao">
            <input type="checkbox" name="ativo" checked={campos.ativo} onChange={alterar} /> Unidade ativa
          </label>
        )}
        {erro && <p className="erro-geral" role="alert">{erro}</p>}
        <div className="acoes">
          <button className="botao" type="submit" disabled={enviando}>
            {editando ? 'Salvar unidade' : 'Cadastrar unidade'}
          </button>
          {editando && <button className="botao botao-leve" type="button" onClick={limpar}>Cancelar</button>}
        </div>
      </form>
    </section>
  );
}
