import { useEffect, useRef, useState } from 'react';
import { mensagensApi, profissionaisApi } from '../api.js';
import useAvisos, { Faixas } from '../hooks/useAvisos.jsx';
import { ROTULO_PERFIL, formatarDataHora, tempoDesde } from '../formatos.js';
import { ouvirTempoReal } from '../tempoReal.js';
import EscolherPaciente from '../components/EscolherPaciente.jsx';

/**
 * RF17 - Comunicação entre profissionais.
 * Médicos e enfermeiros da mesma unidade conversam sobre os pacientes. A mensagem chega na hora
 * (WebSocket), fica guardada (histórico) e pode citar um paciente. O servidor confere que o destinatário
 * é um profissional de saúde ativo (RN42, RN43): a recepção e o administrador não participam.
 */
export default function MensagensPagina({ usuarioLogado, aoLer }) {
  const eu = usuarioLogado.id;
  const [conversas, setConversas] = useState([]);
  const [colegas, setColegas] = useState([]);
  const [aberta, setAberta] = useState(null); // { usuarioId, nome, perfil }
  const [mensagens, setMensagens] = useState([]);
  const [carregando, setCarregando] = useState(false);
  const [texto, setTexto] = useState('');
  const [paciente, setPaciente] = useState(null);
  const [citarPaciente, setCitarPaciente] = useState(false);
  const [enviando, setEnviando] = useState(false);
  const { aviso, erro, setErro, mostrarAviso } = useAvisos();
  const abertaRef = useRef(null);
  abertaRef.current = aberta;
  const fimDaConversa = useRef(null);

  async function carregarConversas() {
    try {
      setConversas(await mensagensApi.conversas());
    } catch (e) {
      setErro(e.message);
    }
  }

  useEffect(() => {
    carregarConversas();
    profissionaisApi.listar()
      .then((lista) => setColegas(lista.filter((p) => p.id !== eu)))
      .catch((e) => setErro(e.message));
  }, [eu]);

  // Mensagem nova em tempo real: entra na conversa aberta e atualiza a caixa de entrada.
  useEffect(() => ouvirTempoReal('mensagem', (m) => {
    const outro = m.remetenteId === eu ? m.destinatarioId : m.remetenteId;
    if (abertaRef.current?.usuarioId === outro) {
      setMensagens((atual) => (atual.some((x) => x.id === m.id) ? atual : [...atual, m]));
      if (m.destinatarioId === eu) mensagensApi.marcarLidas(outro).then(aoLer).catch(() => {});
    }
    carregarConversas();
  }), [eu]);

  useEffect(() => {
    fimDaConversa.current?.scrollIntoView({ block: 'end' });
  }, [mensagens]);

  async function abrir(contato) {
    setAberta(contato);
    setMensagens([]);
    setTexto('');
    setPaciente(null);
    setCitarPaciente(false);
    setCarregando(true);
    try {
      setMensagens(await mensagensApi.conversaCom(contato.usuarioId));
      await mensagensApi.marcarLidas(contato.usuarioId);
      aoLer?.();
      carregarConversas();
      setErro('');
    } catch (e) {
      setErro(e.message);
    } finally {
      setCarregando(false);
    }
  }

  function novaConversa(e) {
    const colega = colegas.find((c) => String(c.id) === e.target.value);
    if (colega) abrir({ usuarioId: colega.id, nome: colega.nome, perfil: colega.perfil });
  }

  async function enviar(e) {
    e.preventDefault();
    if (!texto.trim() || !aberta) return;
    setEnviando(true);
    try {
      const enviada = await mensagensApi.enviar({
        destinatarioId: aberta.usuarioId,
        texto: texto.trim(),
        pacienteId: paciente?.id ?? null,
        pacienteNome: paciente?.nome ?? null,
      });
      setMensagens((atual) => (atual.some((x) => x.id === enviada.id) ? atual : [...atual, enviada]));
      setTexto('');
      setPaciente(null);
      setCitarPaciente(false);
      setErro('');
      carregarConversas();
    } catch (err) {
      setErro(err.message);
    } finally {
      setEnviando(false);
    }
  }

  function teclaNoTexto(e) {
    // Enter envia; Shift+Enter quebra a linha.
    if (e.key === 'Enter' && !e.shiftKey) enviar(e);
  }

  return (
    <>
      <Faixas aviso={aviso} erro={erro} />

      <main className="conteudo">
        <section className="cartao">
          <div className="cartao-topo">
            <h2>Mensagens</h2>
          </div>
          <label className="campo">
            <span>Nova conversa</span>
            <select value="" onChange={novaConversa}>
              <option value="">Escolha um médico ou enfermeiro…</option>
              {colegas.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.nome} · {ROTULO_PERFIL[c.perfil] ?? c.perfil}{c.especialidade ? ` (${c.especialidade})` : ''}
                </option>
              ))}
            </select>
          </label>

          {conversas.length === 0 && <p className="vazio">Nenhuma conversa ainda.</p>}
          <ul className="conversas">
            {conversas.map((c) => (
              <li key={c.usuarioId}>
                <button className={`conversa-item ${aberta?.usuarioId === c.usuarioId ? 'conversa-ativa' : ''}`}
                        onClick={() => abrir(c)}>
                  <span className="conversa-topo">
                    <strong>{c.nome}</strong>
                    {c.naoLidas > 0 && <span className="sino-contagem conversa-contagem">{c.naoLidas}</span>}
                  </span>
                  <span className="linha-secundaria conversa-previa">
                    {c.ultimaEnviadaPorMim ? 'Você: ' : ''}{c.ultimaMensagem}
                  </span>
                  <span className="linha-secundaria">{ROTULO_PERFIL[c.perfil] ?? c.perfil} · {tempoDesde(c.ultimaEm)}</span>
                </button>
              </li>
            ))}
          </ul>
        </section>

        <section className="cartao chat">
          {!aberta && (
            <p className="vazio">
              Escolha uma conversa ou comece uma nova. As mensagens chegam na hora e ficam guardadas no histórico.
            </p>
          )}

          {aberta && (
            <>
              <div className="cartao-topo">
                <h2>{aberta.nome}</h2>
                <span className={`etiqueta etiqueta-${(aberta.perfil ?? '').toLowerCase()}`}>
                  {ROTULO_PERFIL[aberta.perfil] ?? aberta.perfil}
                </span>
              </div>

              <div className="chat-mensagens" aria-live="polite">
                {carregando && <p className="vazio">Carregando…</p>}
                {!carregando && mensagens.length === 0 && <p className="vazio">Nenhuma mensagem ainda. Diga olá!</p>}
                {mensagens.map((m) => {
                  const minha = m.remetenteId === eu;
                  return (
                    <div key={m.id} className={`bolha ${minha ? 'bolha-minha' : ''}`}>
                      {m.pacienteNome && <span className="bolha-paciente">Paciente: {m.pacienteNome}</span>}
                      <span className="bolha-texto">{m.texto}</span>
                      <span className="bolha-hora">
                        {formatarDataHora(m.enviadaEm)}{minha && m.lidaEm ? ' · lida' : ''}
                      </span>
                    </div>
                  );
                })}
                <div ref={fimDaConversa} />
              </div>

              <form className="chat-envio" onSubmit={enviar} noValidate>
                {citarPaciente ? (
                  <EscolherPaciente paciente={paciente} aoEscolher={(p) => { setPaciente(p); if (!p) setCitarPaciente(false); }}
                                    aoFalhar={setErro} />
                ) : (
                  <button type="button" className="botao-link chat-citar" onClick={() => setCitarPaciente(true)}>
                    + Sobre um paciente
                  </button>
                )}
                <label className="campo">
                  <span>Mensagem</span>
                  <textarea rows={3} value={texto} maxLength={2000} onChange={(e) => setTexto(e.target.value)}
                            onKeyDown={teclaNoTexto} placeholder="Escreva e tecle Enter para enviar (Shift+Enter quebra a linha)" />
                </label>
                <div className="acoes">
                  <button className="botao" type="submit" disabled={enviando || !texto.trim()}>
                    {enviando ? 'Enviando…' : 'Enviar'}
                  </button>
                  <button className="botao botao-leve" type="button"
                          onClick={() => { abrir(aberta); mostrarAviso('Conversa atualizada.'); }}>
                    Atualizar
                  </button>
                </div>
              </form>
            </>
          )}
        </section>
      </main>
    </>
  );
}
