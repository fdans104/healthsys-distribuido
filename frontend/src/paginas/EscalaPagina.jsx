import { useCallback, useEffect, useRef, useState } from 'react';
import FullCalendar from '@fullcalendar/react';
import dayGridPlugin from '@fullcalendar/daygrid';
import timeGridPlugin from '@fullcalendar/timegrid';
import interactionPlugin from '@fullcalendar/interaction';
import ptBr from '@fullcalendar/core/locales/pt-br';
import { escalaApi, profissionaisApi } from '../api.js';
import {
  ROTULO_SETOR_PLANTAO, ROTULO_STATUS_PLANTAO, dataHoraLocal, formatarDataHora,
} from '../formatos.js';
import { podeEscalar, temPlantao } from '../permissoes.js';
import useAvisos, { Faixas } from '../hooks/useAvisos.jsx';
import Modal from '../components/Modal.jsx';
import PlantaoForm from '../components/escala/PlantaoForm.jsx';
import PlantaoDetalhes from '../components/escala/PlantaoDetalhes.jsx';

const ATUALIZAR_A_CADA_MS = 30000;

/** Próxima hora cheia, para o botão "+ Novo plantão". */
function proximaHora() {
  const d = new Date();
  d.setHours(d.getHours() + 1, 0, 0, 0);
  return d;
}

/**
 * Escala de plantão da unidade em calendário. O administrador arrasta no calendário para escalar;
 * médico e enfermagem abrem o próprio plantão para registrar entrada e saída.
 */
export default function EscalaPagina({ usuarioLogado }) {
  const perfil = usuarioLogado.perfil;
  const admin = podeEscalar(perfil);
  const calendario = useRef(null);
  const [profissionais, setProfissionais] = useState([]);
  const [setor, setSetor] = useState('');
  const [somenteMeus, setSomenteMeus] = useState(false);
  const [janela, setJanela] = useState(null);
  const { aviso, erro, setErro, mostrarAviso } = useAvisos();

  const recarregar = useCallback(() => calendario.current?.getApi().refetchEvents(), []);
  const fechar = useCallback(() => setJanela(null), []);

  useEffect(() => {
    if (!admin) return;
    profissionaisApi.listar().then(setProfissionais).catch((e) => setErro(e.message));
  }, [admin]);

  useEffect(() => {
    const t = setInterval(recarregar, ATUALIZAR_A_CADA_MS);
    return () => clearInterval(t);
  }, [recarregar]);

  const buscar = useCallback(async ({ start, end }) => {
    try {
      const plantoes = await escalaApi.plantoes({
        inicio: `${dataHoraLocal(start)}:00`,
        fim: `${dataHoraLocal(end)}:00`,
        setor,
        profissionalId: somenteMeus ? usuarioLogado.id : null,
      });
      setErro('');
      return plantoes.map((p) => ({
        id: String(p.id),
        title: `${p.profissionalNome} · ${ROTULO_SETOR_PLANTAO[p.setor]}`,
        start: p.inicio,
        end: p.fim,
        classNames: [`plantao-${p.status.toLowerCase()}`],
        extendedProps: { plantao: p },
      }));
    } catch (e) {
      setErro(e.message);
      throw e;
    }
  }, [setor, somenteMeus, usuarioLogado.id]);

  function abrirNovo(inicio, fim) {
    if (inicio.getTime() < Date.now() - 60000) {
      setErro('Esse horário já passou. Escolha um horário a partir de agora.');
      return;
    }
    setErro('');
    setJanela({ tipo: 'novo', inicio: dataHoraLocal(inicio), fim: dataHoraLocal(fim) });
  }

  function aoMudar(mensagem) {
    setJanela(null);
    mostrarAviso(mensagem);
    recarregar();
  }

  const telaPequena = window.matchMedia('(max-width: 720px)').matches;

  return (
    <>
      <Faixas aviso={aviso} erro={erro} />
      <main className="conteudo conteudo-unico">
        <section className="cartao">
          <div className="cartao-topo">
            <h2>Escala de plantão</h2>
            <div className="acoes">
              <button className="botao botao-leve" onClick={recarregar}>Atualizar</button>
              {admin && (
                <button className="botao"
                        onClick={() => { const d = proximaHora(); abrirNovo(d, new Date(d.getTime() + 6 * 3600000)); }}>
                  + Novo plantão
                </button>
              )}
            </div>
          </div>

          <div className="agenda-filtros">
            <select className="busca" value={setor} onChange={(e) => setSetor(e.target.value)} aria-label="Filtrar por setor">
              <option value="">Todos os setores</option>
              {Object.entries(ROTULO_SETOR_PLANTAO).map(([v, r]) => <option key={v} value={v}>{r}</option>)}
            </select>
            {temPlantao(perfil) && (
              <label className="agenda-opcao">
                <input type="checkbox" checked={somenteMeus} onChange={(e) => setSomenteMeus(e.target.checked)} />
                Só os meus
              </label>
            )}
            <ul className="legenda" aria-label="Cores dos plantões">
              {Object.entries(ROTULO_STATUS_PLANTAO).map(([status, rotulo]) => (
                <li key={status} className={`legenda-plantao-${status.toLowerCase()}`}>{rotulo}</li>
              ))}
            </ul>
          </div>

          {admin && <p className="linha-secundaria">Arraste sobre um horário livre para escalar um profissional.</p>}

          <div className="calendario">
            <FullCalendar
              ref={calendario}
              plugins={[timeGridPlugin, dayGridPlugin, interactionPlugin]}
              locale={ptBr}
              initialView={telaPequena ? 'timeGridDay' : 'timeGridWeek'}
              headerToolbar={{ left: 'prev,next today', center: 'title', right: 'timeGridWeek,timeGridDay' }}
              height={620}
              allDaySlot={false}
              slotDuration="01:00:00"
              scrollTime="06:00:00"
              nowIndicator
              expandRows
              slotEventOverlap={false}
              eventTimeFormat={{ hour: '2-digit', minute: '2-digit' }}
              slotLabelFormat={{ hour: '2-digit', minute: '2-digit' }}
              events={buscar}
              selectable={admin}
              selectMirror
              select={admin ? (info) => { abrirNovo(info.start, info.end); info.view.calendar.unselect(); } : undefined}
              eventClick={(info) => setJanela({ tipo: 'detalhes', plantao: info.event.extendedProps.plantao })}
              eventDidMount={(info) => {
                const p = info.event.extendedProps.plantao;
                info.el.title = `${info.event.title} — ${ROTULO_STATUS_PLANTAO[p.status]}`;
              }}
            />
          </div>
        </section>
      </main>

      {janela?.tipo === 'novo' && (
        <Modal titulo="Novo plantão" aoFechar={fechar}>
          <PlantaoForm inicio={janela.inicio} fim={janela.fim} setor={setor} profissionais={profissionais}
                       onCancelar={fechar}
                       onEscalado={(p) => {
                         calendario.current?.getApi().gotoDate(p.inicio);
                         aoMudar(`${p.profissionalNome} escalado(a) para ${formatarDataHora(p.inicio)}.`);
                       }} />
        </Modal>
      )}
      {janela?.tipo === 'detalhes' && (
        <Modal titulo="Plantão" aoFechar={fechar}>
          <PlantaoDetalhes plantao={janela.plantao} usuarioLogado={usuarioLogado} onMudou={aoMudar} />
        </Modal>
      )}
    </>
  );
}
