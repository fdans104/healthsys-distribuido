import { useCallback, useEffect, useRef, useState } from 'react';
import { mensagensApi } from '../api.js';
import { ouvirTempoReal } from '../tempoReal.js';

/**
 * Quantas mensagens a pessoa ainda não leu (para o número na aba "Mensagens").
 * aoChegar(mensagem) é chamado quando chega uma mensagem de outra pessoa, em tempo real.
 */
export default function useMensagensNaoLidas(ativo, usuarioId, aoChegar) {
  const [total, setTotal] = useState(0);
  const aoChegarRef = useRef(aoChegar);
  aoChegarRef.current = aoChegar;

  const recarregar = useCallback(async () => {
    try {
      setTotal((await mensagensApi.naoLidas()).total);
    } catch {
      // serviço fora do ar: mantém o último número
    }
  }, []);

  useEffect(() => {
    if (!ativo) return undefined;
    recarregar();
    const parar = ouvirTempoReal('mensagem', (m) => {
      if (m.destinatarioId === usuarioId) {
        setTotal((t) => t + 1);
        aoChegarRef.current?.(m);
      }
    });
    const pararReconexao = ouvirTempoReal('reconectado', recarregar);
    return () => {
      parar();
      pararReconexao();
    };
  }, [ativo, usuarioId, recarregar]);

  return { total, recarregar };
}
