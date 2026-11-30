import { useState } from 'react';
import { agendaApi } from '../../api.js';
import { ROTULO_STATUS_CONSULTA, formatarDataHora, formatarHora } from '../../formatos.js';
import { podeAgendar, podeConcluirConsulta } from '../../permissoes.js';
import Campo from '../Campo.jsx';

/** Dados de uma consulta e o que o perfil pode fazer com ela. */
export default function ConsultaDetalhes({ consulta, perfil, onMudou, onFalhou, onComprovante }) {
  const [cancelando, setCancelando] = useState(false);
  const [motivo, setMotivo] = useState('');
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);

  const recepcao = podeAgendar(perfil);
  const aberta = consulta.status === 'AGENDADO' || consulta.status === 'PRESENTE';

  async function executar(acao, mensagem) {
    setEnviando(true);
    setErro('');
    try {
      await acao();
      onMudou(mensagem);
    } catch (e) {
      setErro(e.message);
      if (e.campos?.versao) onFalhou(); // alguém mudou antes: o calendário se atualiza
    } finally {
      setEnviando(false);
    }
  }

  function confirmarCancelamento(e) {
    e.preventDefault();
    if (!motivo.trim()) {
      setErro('Informe o motivo do cancelamento.');
      return;
    }
    executar(() => agendaApi.cancelar(consulta.id, { motivo, versao: consulta.versao }),
      `Consulta de ${consulta.pacienteNome} cancelada.`);
  }

  return (
    <>
      <dl className="dados">
        <Linha rotulo="Paciente" valor={consulta.pacienteNome} />
        <Linha rotulo="Médico"
               valor={`${consulta.medicoNome}${consulta.especialidade ? ` — ${consulta.especialidade}` : ''}`} />
        <Linha rotulo="Sala" valor={consulta.sala} />
        <Linha rotulo="Quando" valor={`${formatarDataHora(consulta.inicio)} às ${formatarHora(consulta.fim)}`} />
        <Linha rotulo="Situação" valor={ROTULO_STATUS_CONSULTA[consulta.status]} />
        {consulta.checkinEm && <Linha rotulo="Chegada" valor={formatarDataHora(consulta.checkinEm)} />}
        {consulta.motivoCancelamento && <Linha rotulo="Motivo do cancelamento" valor={consulta.motivoCancelamento} />}
        {consulta.criadoPorNome && <Linha rotulo="Marcada por" valor={consulta.criadoPorNome} />}
      </dl>

      {erro && <p className="erro-geral" role="alert">{erro}</p>}

      {cancelando ? (
        <form onSubmit={confirmarCancelamento} noValidate>
          <Campo rotulo="Motivo do cancelamento">
            <input value={motivo} onChange={(e) => setMotivo(e.target.value)} maxLength={255} autoFocus
                   placeholder="Ex.: paciente pediu para remarcar" />
          </Campo>
          <div className="acoes">
            <button className="botao botao-perigo" type="submit" disabled={enviando}>Confirmar cancelamento</button>
            <button className="botao botao-leve" type="button" onClick={() => { setCancelando(false); setErro(''); }}>
              Voltar
            </button>
          </div>
        </form>
      ) : (
        <div className="acoes">
          {recepcao && consulta.status === 'AGENDADO' && (
            <>
              <button className="botao" disabled={enviando}
                      onClick={() => executar(() => agendaApi.checkin(consulta.codigoCheckin),
                        `Check-in de ${consulta.pacienteNome} registrado.`)}>
                Registrar chegada
              </button>
              <button className="botao botao-leve" onClick={() => onComprovante(consulta)}>Comprovante</button>
            </>
          )}
          {podeConcluirConsulta(perfil) && consulta.status === 'PRESENTE' && (
            <button className="botao" disabled={enviando}
                    onClick={() => executar(() => agendaApi.concluir(consulta.id, consulta.versao),
                      `Consulta de ${consulta.pacienteNome} concluída.`)}>
              Concluir consulta
            </button>
          )}
          {recepcao && aberta && (
            <button className="botao botao-perigo" onClick={() => setCancelando(true)}>Cancelar consulta</button>
          )}
        </div>
      )}
    </>
  );
}

function Linha({ rotulo, valor }) {
  return (
    <div className="dados-linha">
      <dt>{rotulo}</dt>
      <dd>{valor}</dd>
    </div>
  );
}
