// Operação offline e sincronização (RF22, RNF25, RN52 a RN54).
//
// O que funciona sem conexão (as "operações definidas para funcionamento offline"):
//   - abrir triagem e registrar a avaliação/classificação de risco;
//   - cadastrar e atualizar os dados do paciente;
//   - registrar alergia, vacina e atendimento na ficha clínica.
// Como funciona:
//   1. Sem conexão, o pedido vai para uma FILA guardada neste navegador (localStorage), marcada como
//      "pendente de sincronização". Nada se perde ao fechar a aba ou desligar o computador.
//   2. As telas continuam mostrando os últimos dados recebidos do servidor (CACHE local).
//   3. Quando a conexão volta, a fila é enviada sozinha, na ordem em que foi feita.
//   4. RN54: cada edição leva a "versao" do registro que estava na tela. Se outra pessoa salvou antes,
//      o servidor responde 409 e NADA é sobrescrito: o item vai para a lista de conflitos e a pessoa
//      é avisada para carregar a versão mais recente e refazer a alteração.
// A fila e o cache são separados por usuário. O cache é apagado ao sair do sistema (LGPD).

const PREFIXO = 'healthsys.offline';
const LIMITE_CACHE = 80;

const ouvintes = new Set();
let sincronizando = false;
let ultimoResultado = null;
let usandoCache = false;

function ler(chave, padrao) {
  try {
    const valor = JSON.parse(localStorage.getItem(chave));
    return valor ?? padrao;
  } catch {
    return padrao;
  }
}

function gravar(chave, valor) {
  try {
    localStorage.setItem(chave, JSON.stringify(valor));
    return true;
  } catch {
    return false; // navegador sem espaço ou em aba privada
  }
}

function avisar() {
  ouvintes.forEach((fn) => {
    try {
      fn();
    } catch {
      // ignora
    }
  });
}

/** Chama fn() sempre que a fila, os conflitos ou o estado do cache mudarem. Devolve a função para parar. */
export function ouvirOffline(fn) {
  ouvintes.add(fn);
  return () => ouvintes.delete(fn);
}

const chaveFila = (usuarioId) => `${PREFIXO}.fila.${usuarioId}`;
const chaveConflitos = (usuarioId) => `${PREFIXO}.conflitos.${usuarioId}`;
const chaveCache = (usuarioId) => `${PREFIXO}.cache.${usuarioId}`;

// ---------- Fila de pendentes ----------

export function filaDe(usuarioId) {
  return usuarioId == null ? [] : ler(chaveFila(usuarioId), []);
}

export function conflitosDe(usuarioId) {
  return usuarioId == null ? [] : ler(chaveConflitos(usuarioId), []);
}

function novoId() {
  if (typeof crypto !== 'undefined' && crypto.randomUUID) return crypto.randomUUID();
  return `${Date.now()}-${Math.random().toString(16).slice(2)}`;
}

/** Guarda um pedido para enviar depois. Devolve o item guardado, ou null se não houver espaço. */
export function enfileirar(usuarioId, { metodo, caminho, corpo, descricao }) {
  if (usuarioId == null) return null;
  const item = { id: novoId(), metodo, caminho, corpo, descricao, criadoEm: new Date().toISOString() };
  if (!gravar(chaveFila(usuarioId), [...filaDe(usuarioId), item])) return null;
  avisar();
  return item;
}

export function dispensarConflito(usuarioId, id) {
  gravar(chaveConflitos(usuarioId), conflitosDe(usuarioId).filter((c) => c.id !== id));
  avisar();
}

export function resultadoDaUltimaSincronizacao() {
  return ultimoResultado;
}

export function esquecerResultado() {
  ultimoResultado = null;
  avisar();
}

/**
 * Envia a fila na ordem. enviar(item) devolve:
 *   { tipo: 'ok' } | { tipo: 'recusado', status, mensagem } | { tipo: 'sem-rede' } | { tipo: 'sessao' }.
 * Para no primeiro "sem-rede"/"sessao" (tenta de novo depois). Recusados (ex.: conflito RN54) saem da fila
 * e vão para a lista de conflitos, sem sobrescrever nada no servidor.
 */
export async function sincronizar(usuarioId, enviar) {
  if (sincronizando || usuarioId == null || filaDe(usuarioId).length === 0) return null;
  sincronizando = true;
  const resultado = { enviados: 0, recusados: 0, restantes: 0 };
  try {
    for (;;) {
      const fila = filaDe(usuarioId);
      if (fila.length === 0) break;
      const item = fila[0];
      const r = await enviar(item);
      if (r.tipo === 'ok') {
        resultado.enviados += 1;
      } else if (r.tipo === 'recusado') {
        resultado.recusados += 1;
        gravar(chaveConflitos(usuarioId), [...conflitosDe(usuarioId),
          { ...item, status: r.status, mensagem: r.mensagem, recusadoEm: new Date().toISOString() }]);
      } else {
        break; // sem conexão ou sessão expirada: fica na fila
      }
      gravar(chaveFila(usuarioId), filaDe(usuarioId).filter((i) => i.id !== item.id));
      avisar();
    }
  } finally {
    sincronizando = false;
  }
  resultado.restantes = filaDe(usuarioId).length;
  if (resultado.enviados || resultado.recusados) {
    ultimoResultado = { ...resultado, em: new Date().toISOString() };
  }
  avisar();
  return resultado;
}

// ---------- Cache das leituras ----------

export function lerCache(usuarioId, caminho) {
  if (usuarioId == null) return null;
  return ler(chaveCache(usuarioId), {})[caminho] ?? null;
}

/** Guarda a última resposta de uma leitura. Mantém só as 80 mais recentes. */
export function salvarCache(usuarioId, caminho, dados) {
  if (usuarioId == null) return;
  const cache = ler(chaveCache(usuarioId), {});
  cache[caminho] = { dados, salvoEm: new Date().toISOString() };
  const chaves = Object.keys(cache);
  if (chaves.length > LIMITE_CACHE) {
    chaves.sort((a, b) => cache[a].salvoEm.localeCompare(cache[b].salvoEm))
      .slice(0, chaves.length - LIMITE_CACHE)
      .forEach((c) => delete cache[c]);
  }
  if (!gravar(chaveCache(usuarioId), cache)) {
    // sem espaço: recomeça o cache só com esta resposta
    gravar(chaveCache(usuarioId), { [caminho]: cache[caminho] });
  }
}

export function limparCache(usuarioId) {
  try {
    localStorage.removeItem(chaveCache(usuarioId));
  } catch {
    // ignora
  }
  definirUsandoCache(false);
}

export function estaUsandoCache() {
  return usandoCache;
}

export function definirUsandoCache(valor) {
  if (usandoCache === valor) return;
  usandoCache = valor;
  avisar();
}
