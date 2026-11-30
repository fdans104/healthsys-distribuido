import { useState } from 'react';
import { agendaApi } from '../../api.js';
import { SALAS } from '../../formatos.js';
import Campo from '../Campo.jsx';
import EscolherPaciente from '../EscolherPaciente.jsx';

const DURACOES = [15, 30, 45, 60];

/** Marcar consulta: paciente, médico, sala, dia/horário e duração. O conflito aparece aqui, com o motivo. */
export default function AgendarForm({ inicio, medicos, medicoId, onAgendada, onCancelar }) {
  const [paciente, setPaciente] = useState(null);
  const [campos, setCampos] = useState({ medicoId: medicoId || '', sala: '', inicio, duracaoMinutos: '30' });
  const [errosCampo, setErrosCampo] = useState({});
  const [erroGeral, setErroGeral] = useState('');
  const [enviando, setEnviando] = useState(false);

  function alterar(e) {
    setCampos({ ...campos, [e.target.name]: e.target.value });
  }

  async function enviar(e) {
    e.preventDefault();
    const faltando = {};
    if (!paciente) faltando.pacienteId = 'Escolha o paciente';
    if (!campos.medicoId) faltando.medicoId = 'Escolha o médico';
    if (!campos.sala.trim()) faltando.sala = 'Informe a sala';
    if (!campos.inicio) faltando.inicio = 'Informe o dia e o horário';
    setErrosCampo(faltando);
    setErroGeral('');
    if (Object.keys(faltando).length) return;

    setEnviando(true);
    try {
      onAgendada(await agendaApi.agendar({
        pacienteId: paciente.id,
        medicoId: Number(campos.medicoId),
        sala: campos.sala,
        inicio: campos.inicio,
        duracaoMinutos: Number(campos.duracaoMinutos),
      }));
    } catch (err) {
      setErrosCampo(err.campos || {});
      setErroGeral(err.message);
    } finally {
      setEnviando(false);
    }
  }

  return (
    <form onSubmit={enviar} noValidate>
      <EscolherPaciente paciente={paciente} aoEscolher={setPaciente} erro={errosCampo.pacienteId}
                        aoFalhar={setErroGeral} />

      <Campo rotulo="Médico" erro={errosCampo.medicoId}>
        <select name="medicoId" value={campos.medicoId} onChange={alterar}>
          <option value="">Escolha…</option>
          {medicos.map((m) => (
            <option key={m.id} value={m.id}>{m.nome}{m.especialidade ? ` — ${m.especialidade}` : ''}</option>
          ))}
        </select>
      </Campo>
      {medicos.length === 0 && <p className="nota">Nenhum médico ativo cadastrado. Peça ao administrador.</p>}

      <Campo rotulo="Sala / consultório" erro={errosCampo.sala}>
        <input name="sala" value={campos.sala} onChange={alterar} list="salas" placeholder="CONS-01" maxLength={20} />
      </Campo>
      <datalist id="salas">
        {SALAS.map((s) => <option key={s} value={s} />)}
      </datalist>

      <div className="campo-duplo">
        <Campo rotulo="Dia e horário" erro={errosCampo.inicio}>
          <input name="inicio" type="datetime-local" value={campos.inicio} onChange={alterar} />
        </Campo>
        <Campo rotulo="Duração" erro={errosCampo.duracaoMinutos}>
          <select name="duracaoMinutos" value={campos.duracaoMinutos} onChange={alterar}>
            {DURACOES.map((d) => <option key={d} value={d}>{d} minutos</option>)}
          </select>
        </Campo>
      </div>

      {erroGeral && <p className="erro-geral" role="alert">{erroGeral}</p>}

      <div className="acoes">
        <button className="botao" type="submit" disabled={enviando}>{enviando ? 'Agendando…' : 'Agendar consulta'}</button>
        <button className="botao botao-leve" type="button" onClick={onCancelar}>Cancelar</button>
      </div>
    </form>
  );
}
