import { useCallback, useEffect, useRef, useState } from 'react';
import { notificacoesApi } from '../api.js';
import { ouvirEstadoTempoReal, ouvirTempoReal } from '../tempoReal.js';

const CONSULTA_DE_SEGURANCA = 30000;

/**
 * Notificações da pessoa logada.
 * - Tempo real: recebe cada aviso pelo canal WebSocket compartilhado (tempoReal.js), que reconecta sozinho.
 * - Segurança: a cada 30 s confere a lista pelo jeito normal, caso algum aviso tenha chegado com o canal fora,
 *   e recarrega logo que o canal volta.
 * - aoChegar(notificacao) é chamado para cada aviso novo recebido em tempo real (usado para os alertas na tela).
 */
export default function useNotificacoes(ativo, aoChegar) {
  const [lista, setLista] = useState([]);
  const [naoLidas, setNaoLidas] = useState(0);
  const [aoVivo, setAoVivo] = useState(false);
  const aoChegarRef = useRef(aoChegar);
  aoChegarRef.current = aoChegar;

  const recarregar = useCallback(async () => {
    try {
      const [itens, contagem] = await Promise.all([notificacoesApi.listar(), notificacoesApi.naoLidas()]);
      setLista(itens);
      setNaoLidas(contagem.total);
    } catch {
      // serviço de notificações fora do ar: o resto do sistema continua funcionando
    }
  }, []);

  useEffect(() => {
    if (!ativo) return undefined;
    const pararNotificacoes = ouvirTempoReal('notificacao', (n) => {
      setLista((atual) => [n, ...atual.filter((x) => x.id !== n.id)].slice(0, 50));
      setNaoLidas((total) => total + 1);
      aoChegarRef.current?.(n);
    });
    const pararReconexao = ouvirTempoReal('reconectado', recarregar);
    const pararEstado = ouvirEstadoTempoReal((estado) => setAoVivo(estado !== 'desconectado'));

    recarregar();
    const consulta = setInterval(recarregar, CONSULTA_DE_SEGURANCA);
    return () => {
      pararNotificacoes();
      pararReconexao();
      pararEstado();
      clearInterval(consulta);
    };
  }, [ativo, recarregar]);

  async function marcarLida(n) {
    if (n.lida) return;
    setLista((atual) => atual.map((x) => (x.id === n.id ? { ...x, lida: true } : x)));
    setNaoLidas((total) => Math.max(0, total - 1));
    try {
      await notificacoesApi.marcarLida(n.id);
    } catch {
      recarregar();
    }
  }

  async function marcarTodas() {
    setLista((atual) => atual.map((x) => ({ ...x, lida: true })));
    setNaoLidas(0);
    try {
      await notificacoesApi.marcarTodas();
    } catch {
      recarregar();
    }
  }

  return { lista, naoLidas, aoVivo, marcarLida, marcarTodas, recarregar };
}
