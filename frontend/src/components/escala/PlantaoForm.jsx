import { useState } from 'react';
import { escalaApi } from '../../api.js';
import { ROTULO_PERFIL, ROTULO_SETOR_PLANTAO } from '../../formatos.js';
import Campo from '../Campo.jsx';

/** Escalar um profissional (somente ADMIN). Início e fim já vêm do horário arrastado no calendário. */
export default function PlantaoForm({ inicio, fim, setor, profissionais, onEscalado, onCancelar }) {
  const [campos, setCampos] = useState({ profissionalId: '', setor: setor || 'EMERGENCIA', inicio, fim });
  const [errosCampo, setErrosCampo] = useState({});
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);

  const alterar = (e) => setCampos({ ...campos, [e.target.name]: e.target.value });

  async function enviar(e) {
    e.preventDefault();
    setEnviando(true);
    setErrosCampo({});
    setErro('');
    try {
      onEscalado(await escalaApi.escalar({ ...campos, profissionalId: Number(campos.profissionalId) || null }));
    } catch (err) {
      setErrosCampo(err.campos || {});
      setErro(err.message);
    } finally {
      setEnviando(false);
    }
  }

  return (
    <form onSubmit={enviar} noValidate>
      <Campo rotulo="Profissional" erro={errosCampo.profissionalId}>
        <select name="profissionalId" value={campos.profissionalId} onChange={alterar}>
          <option value="">Escolha…</option>
          {profissionais.map((p) => (
            <option key={p.id} value={p.id}>{p.nome} ({ROTULO_PERFIL[p.perfil]})</option>
          ))}
        </select>
      </Campo>
      {profissionais.length === 0 && (
        <p className="nota">Nenhum médico ou enfermeiro ativo nesta unidade. Cadastre-os na tela Usuários.</p>
      )}
      <Campo rotulo="Setor" erro={errosCampo.setor}>
        <select name="setor" value={campos.setor} onChange={alterar}>
          {Object.entries(ROTULO_SETOR_PLANTAO).map(([v, r]) => <option key={v} value={v}>{r}</option>)}
        </select>
      </Campo>
      <div className="campo-duplo">
        <Campo rotulo="Início" erro={errosCampo.inicio}>
          <input type="datetime-local" name="inicio" value={campos.inicio} onChange={alterar} />
        </Campo>
        <Campo rotulo="Fim" erro={errosCampo.fim}>
          <input type="datetime-local" name="fim" value={campos.fim} onChange={alterar} />
        </Campo>
      </div>
      {erro && <p className="erro-geral" role="alert">{erro}</p>}
      <div className="acoes">
        <button className="botao" type="submit" disabled={enviando}>{enviando ? 'Salvando…' : 'Escalar'}</button>
        <button className="botao botao-leve" type="button" onClick={onCancelar}>Cancelar</button>
      </div>
    </form>
  );
}
