// Canal em tempo real (RNF06): UMA conexão por aba, compartilhada pelo sino de notificações e pelas mensagens.
//
// - Principal: WebSocket em /api/v1/notificacoes/ws. Ao abrir, a primeira mensagem leva o token
//   ({ tipo: 'autenticar', token }); o servidor responde { tipo: 'conectado' } e passa a mandar
//   { tipo: 'notificacao' | 'mensagem', dados }.
// - Plano B: se o WebSocket falhar 3 vezes seguidas (ex.: proxy que bloqueia), usa Server-Sent Events.
// - Se a conexão cair, tenta de novo sozinho (2 s, 4 s, 8 s... até 30 s).
// - Código 4401 no fechamento: token recusado, a sessão expirou.
import { encerrarSessaoExpirada, notificacoesApi, tokenDaSessao } from './api.js';

const ESPERA_MINIMA = 2000;
const ESPERA_MAXIMA = 30000;
const FALHAS_ATE_PLANO_B = 3;
const TOKEN_RECUSADO = 4401;

const ouvintes = new Map(); // tipo do evento -> Set de funções
const ouvintesDoEstado = new Set();
let assinantes = 0;
let estado = 'desconectado'; // 'websocket' | 'sse' | 'desconectado'
let socket = null;
let controleSse = null;
let temporizador = null;
let espera = ESPERA_MINIMA;
let falhasSeguidas = 0;

/**
 * Recebe os eventos de um tipo ("notificacao" ou "mensagem"). Abre a conexão no primeiro assinante
 * e fecha quando não sobra nenhum (ex.: ao sair do sistema). Devolve a função para cancelar.
 */
export function ouvirTempoReal(tipo, fn) {
  if (!ouvintes.has(tipo)) ouvintes.set(tipo, new Set());
  ouvintes.get(tipo).add(fn);
  assinantes += 1;
  if (assinantes === 1) conectar();
  return () => {
    ouvintes.get(tipo)?.delete(fn);
    assinantes -= 1;
    if (assinantes === 0) desconectar();
  };
}

/** Acompanha o estado da conexão: chama fn('websocket' | 'sse' | 'desconectado'). */
export function ouvirEstadoTempoReal(fn) {
  ouvintesDoEstado.add(fn);
  fn(estado);
  return () => ouvintesDoEstado.delete(fn);
}

function mudarEstado(novo) {
  if (estado === novo) return;
  estado = novo;
  ouvintesDoEstado.forEach((fn) => fn(novo));
}

function emitir(tipo, dados) {
  ouvintes.get(tipo)?.forEach((fn) => {
    try {
      fn(dados);
    } catch {
      // erro de uma tela não derruba as outras
    }
  });
}

function conectar() {
  clearTimeout(temporizador);
  if (!tokenDaSessao()) return;
  if (falhasSeguidas >= FALHAS_ATE_PLANO_B || typeof WebSocket === 'undefined') {
    conectarSse();
  } else {
    conectarWebSocket();
  }
}

function agendarNovaTentativa() {
  if (assinantes === 0) return;
  clearTimeout(temporizador);
  temporizador = setTimeout(conectar, espera);
  espera = Math.min(espera * 2, ESPERA_MAXIMA);
}

function conectarWebSocket() {
  const protocolo = window.location.protocol === 'https:' ? 'wss' : 'ws';
  const este = new WebSocket(`${protocolo}://${window.location.host}/api/v1/notificacoes/ws`);
  socket = este;
  let autenticado = false;

  este.onopen = () => este.send(JSON.stringify({ tipo: 'autenticar', token: tokenDaSessao() }));

  este.onmessage = (e) => {
    let mensagem;
    try {
      mensagem = JSON.parse(e.data);
    } catch {
      return;
    }
    if (mensagem.tipo === 'conectado') {
      autenticado = true;
      espera = ESPERA_MINIMA;
      falhasSeguidas = 0;
      mudarEstado('websocket');
      emitir('reconectado', null);
      return;
    }
    if (mensagem.tipo !== 'ping') emitir(mensagem.tipo, mensagem.dados);
  };

  este.onclose = (e) => {
    if (socket !== este) return; // conexão antiga, já substituída
    socket = null;
    mudarEstado('desconectado');
    if (e.code === TOKEN_RECUSADO) {
      encerrarSessaoExpirada();
      return;
    }
    if (!autenticado) falhasSeguidas += 1;
    agendarNovaTentativa();
  };
}

async function conectarSse() {
  const controle = new AbortController();
  controleSse = controle;
  try {
    await notificacoesApi.ouvir({
      sinal: controle.signal,
      aoConectar: () => {
        espera = ESPERA_MINIMA;
        mudarEstado('sse');
        emitir('reconectado', null);
      },
      aoEvento: emitir,
    });
  } catch (e) {
    if (e?.status === 401) return; // sessão encerrada: o App volta para o login
  }
  if (controleSse !== controle) return;
  controleSse = null;
  mudarEstado('desconectado');
  falhasSeguidas = 0; // na próxima, tenta o WebSocket de novo
  agendarNovaTentativa();
}

function desconectar() {
  clearTimeout(temporizador);
  espera = ESPERA_MINIMA;
  falhasSeguidas = 0;
  const atual = socket;
  socket = null;
  if (atual) atual.close(1000, 'saiu');
  const controle = controleSse;
  controleSse = null;
  if (controle) controle.abort();
  mudarEstado('desconectado');
}
