import { useCallback, useEffect, useRef, useState } from 'react';
import FullCalendar from '@fullcalendar/react';
import dayGridPlugin from '@fullcalendar/daygrid';
import timeGridPlugin from '@fullcalendar/timegrid';
import interactionPlugin from '@fullcalendar/interaction';
import ptBr from '@fullcalendar/core/locales/pt-br';
import { agendaApi, profissionaisApi } from '../api.js';
import { ROTULO_STATUS_CONSULTA, dataHoraLocal, formatarDataHora } from '../formatos.js';
import { podeAgendar } from '../permissoes.js';
import useAvisos, { Faixas } from '../hooks/useAvisos.jsx';
import Modal from '../components/Modal.jsx';
import AgendarForm from '../components/agenda/AgendarForm.jsx';
import CheckinForm from '../components/agenda/CheckinForm.jsx';
import Comprovante from '../components/agenda/Comprovante.jsx';
import ConsultaDetalhes from '../components/agenda/ConsultaDetalhes.jsx';

const ATUALIZAR_A_CADA_MS = 30000; // chegadas, faltas e marcações de outras pessoas aparecem sozinhas

/** Próximo horário "cheio" de 30 em 30 minutos, sugerido no botão "+ Nova consulta". */
function proximoHorario() {
  const d = new Date();
  d.setMinutes(d.getMinutes() < 30 ? 30 : 60, 0, 0);
  return d;
}

/**
 * Agenda de consultas em calendário (semana ou dia).
 * A recepção marca clicando num horário livre, entrega o comprovante com QR e faz o check-in;
 * o médico vê as próprias consultas e conclui o atendimento.
 */
export default function AgendaPagina({ usuarioLogado }) {
  const perfil = usuarioLogado.perfil;
  const recepcao = podeAgendar(perfil);
  const calendario = useRef(null);
  const [medicos, setMedicos] = useState([]);
  const [medicoId, setMedicoId] = useState('');
  const [verCanceladas, setVerCanceladas] = useState(false);
  const [janela, setJanela] = useState(null); // { tipo: 'agendar' | 'detalhes' | 'comprovante', ... }
  const { aviso, erro, setErro, mostrarAviso } = useAvisos();

  const recarregar = useCallback(() => calendario.current?.getApi().refetchEvents(), []);
  const fechar = useCallback(() => setJanela(null), []);

  useEffect(() => {
    if (!recepcao) return;
    profissionaisApi.listar({ perfil: 'MEDICO' }).then(setMedicos).catch((e) => setErro(e.message));
  }, [recepcao]);

  useEffect(() => {
    const t = setInterval(recarregar, ATUALIZAR_A_CADA_MS);
    return () => clearInterval(t);
  }, [recarregar]);

  // Chamado pelo calendário sempre que o período visível muda (e a cada refetch).
  const buscarConsultas = useCallback(async ({ start, end }) => {
    try {
      const consultas = await agendaApi.consultas({
        inicio: `${dataHoraLocal(start)}:00`,
        fim: `${dataHoraLocal(end)}:00`,
        medicoId,
      });
      setErro('');
      return consultas
        .filter((c) => verCanceladas || c.status !== 'CANCELADO')
        .map((c) => ({
          id: String(c.id),
          title: `${c.pacienteNome} · ${c.sala}${recepcao ? ` · ${c.medicoNome}` : ''}`,
          start: c.inicio,
          end: c.fim,
          classNames: [`consulta-${c.status.toLowerCase()}`],
          extendedProps: { consulta: c },
        }));
    } catch (e) {
      setErro(e.message);
      throw e;
    }
  }, [medicoId, verCanceladas, recepcao]);

  function abrirAgendamento(quando) {
    // Folga de um minuto: o horário que está começando agora ainda pode ser marcado.
    if (quando.getTime() < Date.now() - 60000) {
      setErro('Esse horário já passou. Escolha um horário a partir de agora.');
      return;
    }
    setErro('');
    setJanela({ tipo: 'agendar', inicio: dataHoraLocal(quando) });
  }

  function aoAgendar(consulta) {
    mostrarAviso(`Consulta de ${consulta.pacienteNome} marcada para ${formatarDataHora(consulta.inicio)}.`);
    setJanela({ tipo: 'comprovante', consulta });
    calendario.current?.getApi().gotoDate(consulta.inicio);
    recarregar();
  }

  function aoMudar(mensagem) {
    setJanela(null);
    mostrarAviso(mensagem);
    recarregar();
  }

  const telaPequena = window.matchMedia('(max-width: 720px)').matches;
  // O calendário abre uma hora antes de agora, para as consultas do momento já aparecerem.
  const [rolagemInicial] = useState(() => `${String(Math.max(new Date().getHours() - 1, 0)).padStart(2, '0')}:00:00`);

  return (
    <>
      <Faixas aviso={aviso} erro={erro} />

      <main className="conteudo conteudo-unico">
        {recepcao && <CheckinForm onRegistrado={recarregar} />}

        <section className="cartao">
          <div className="cartao-topo">
            <h2>{recepcao ? 'Agenda de consultas' : 'Minhas consultas'}</h2>
            <div className="acoes">
              <button className="botao botao-leve" onClick={recarregar}>Atualizar</button>
              {recepcao && (
                <button className="botao" onClick={() => abrirAgendamento(proximoHorario())}>+ Nova consulta</button>
              )}
            </div>
          </div>

          <div className="agenda-filtros">
            {recepcao && (
              <select className="busca" value={medicoId} onChange={(e) => setMedicoId(e.target.value)}
                      aria-label="Filtrar por médico">
                <option value="">Todos os médicos</option>
                {medicos.map((m) => (
                  <option key={m.id} value={m.id}>{m.nome}{m.especialidade ? ` — ${m.especialidade}` : ''}</option>
                ))}
              </select>
            )}
            <label className="agenda-opcao">
              <input type="checkbox" checked={verCanceladas} onChange={(e) => setVerCanceladas(e.target.checked)} />
              Mostrar canceladas
            </label>
            <ul className="legenda" aria-label="Cores das consultas">
              {Object.entries(ROTULO_STATUS_CONSULTA).map(([status, rotulo]) => (
                <li key={status} className={`legenda-${status.toLowerCase()}`}>{rotulo}</li>
              ))}
            </ul>
          </div>

          {recepcao && <p className="linha-secundaria">Clique num horário livre para marcar uma consulta.</p>}

          <div className="calendario">
            <FullCalendar
              ref={calendario}
              plugins={[timeGridPlugin, dayGridPlugin, interactionPlugin]}
              locale={ptBr}
              initialView={telaPequena ? 'timeGridDay' : 'timeGridWeek'}
              headerToolbar={{ left: 'prev,next today', center: 'title', right: 'timeGridWeek,timeGridDay' }}
              height={620}
              allDaySlot={false}
              slotDuration="00:30:00"
              scrollTime={rolagemInicial}
              nowIndicator
              expandRows
              slotEventOverlap={false}
              eventTimeFormat={{ hour: '2-digit', minute: '2-digit' }}
              slotLabelFormat={{ hour: '2-digit', minute: '2-digit' }}
              events={buscarConsultas}
              dateClick={recepcao ? (info) => abrirAgendamento(info.date) : undefined}
              eventClick={(info) => setJanela({ tipo: 'detalhes', consulta: info.event.extendedProps.consulta })}
              eventDidMount={(info) => {
                const c = info.event.extendedProps.consulta;
                info.el.title = `${info.event.title} — ${ROTULO_STATUS_CONSULTA[c.status]}`;
              }}
            />
          </div>
        </section>
      </main>

      {janela?.tipo === 'agendar' && (
        <Modal titulo="Nova consulta" aoFechar={fechar}>
          <AgendarForm inicio={janela.inicio} medicos={medicos} medicoId={medicoId}
                       onAgendada={aoAgendar} onCancelar={fechar} />
        </Modal>
      )}
      {janela?.tipo === 'detalhes' && (
        <Modal titulo="Consulta" aoFechar={fechar}>
          <ConsultaDetalhes consulta={janela.consulta} perfil={perfil} onMudou={aoMudar} onFalhou={recarregar}
                            onComprovante={(consulta) => setJanela({ tipo: 'comprovante', consulta })} />
        </Modal>
      )}
      {janela?.tipo === 'comprovante' && (
        <Modal titulo="Comprovante" aoFechar={fechar}>
          <Comprovante consulta={janela.consulta} onFechar={fechar} />
        </Modal>
      )}
    </>
  );
}
