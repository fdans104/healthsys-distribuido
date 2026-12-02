import { useState } from 'react';
import { triagemApi } from '../../api.js';
import Campo from '../Campo.jsx';
import EscolherPaciente from '../EscolherPaciente.jsx';

/**
 * RF14: abrir a triagem. Escolhe o paciente pela busca (ou já vem escolhido, quando aberta pela ficha),
 * informa a queixa principal e se é presencial ou teletriagem (por telefone ou vídeo).
 */
export default function NovaTriagemForm({ pacienteFixo, onAberta, onCancelar }) {
  const [paciente, setPaciente] = useState(pacienteFixo ?? null);
  const [queixa, setQueixa] = useState('');
  const [modalidade, setModalidade] = useState('PRESENCIAL');
  const [errosCampo, setErrosCampo] = useState({});
  const [erroGeral, setErroGeral] = useState('');
  const [enviando, setEnviando] = useState(false);

  async function enviar(e) {
    e.preventDefault();
    if (!paciente) {
      setErrosCampo({ pacienteId: 'Escolha o paciente' });
      return;
    }
    setEnviando(true);
    setErrosCampo({});
    setErroGeral('');
    try {
      const triagem = await triagemApi.abrir({ pacienteId: paciente.id, queixaPrincipal: queixa, modalidade },
        { pacienteNome: paciente.nome });
      onAberta(triagem);
    } catch (err) {
      setErrosCampo(err.campos || {});
      setErroGeral(err.message);
    } finally {
      setEnviando(false);
    }
  }

  return (
    <form onSubmit={enviar} noValidate>
      <EscolherPaciente paciente={paciente} aoEscolher={setPaciente} fixo={Boolean(pacienteFixo)}
                        erro={errosCampo.pacienteId} aoFalhar={setErroGeral} />

      <Campo rotulo="Modalidade" erro={errosCampo.modalidade}>
        <select value={modalidade} onChange={(e) => setModalidade(e.target.value)}>
          <option value="PRESENCIAL">Presencial (o paciente está na unidade)</option>
          <option value="REMOTA">Teletriagem (por telefone ou vídeo)</option>
        </select>
      </Campo>

      <Campo rotulo="Queixa principal" erro={errosCampo.queixaPrincipal}>
        <input value={queixa} onChange={(e) => setQueixa(e.target.value)} placeholder="Ex.: dor no peito, febre há 2 dias" />
      </Campo>

      {erroGeral && <p className="erro-geral">{erroGeral}</p>}

      <div className="acoes">
        <button className="botao" type="submit" disabled={enviando}>{enviando ? 'Abrindo…' : 'Abrir triagem'}</button>
        {onCancelar && <button className="botao botao-leve" type="button" onClick={onCancelar}>Cancelar</button>}
      </div>
    </form>
  );
}
