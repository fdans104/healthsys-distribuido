import { useEffect, useState } from 'react';
import { sincronizarPendentes, usuarioAtualId } from '../api.js';
import {
  conflitosDe, dispensarConflito, esquecerResultado, estaUsandoCache, filaDe, ouvirOffline,
  resultadoDaUltimaSincronizacao,
} from '../offline.js';
import { formatarDataHora } from '../formatos.js';

const INTERVALO_SINCRONIZACAO = 15000;
const TEMPO_DO_RESULTADO = 8000;

/**
 * Faixa da operação offline (RF22, RNF25): mostra quando está sem conexão, quantos registros aguardam
 * sincronização, o resultado da sincronização e os conflitos (RN54), que precisam de ação da pessoa.
 * Também dispara a sincronização: quando a conexão volta, ao entrar e a cada 15 s enquanto houver pendentes.
 */
export default function SincronizacaoOffline() {
  const [online, setOnline] = useState(() => (typeof navigator === 'undefined' ? true : navigator.onLine));
  const [, setVersao] = useState(0);
  const [aberta, setAberta] = useState(false);
  const usuarioId = usuarioAtualId();

  useEffect(() => {
    const atualizar = () => setVersao((v) => v + 1);
    const pararOuvir = ouvirOffline(atualizar);
    const ficouOnline = () => {
      setOnline(true);
      sincronizarPendentes();
    };
    const ficouOffline = () => setOnline(false);
    window.addEventListener('online', ficouOnline);
    window.addEventListener('offline', ficouOffline);
    sincronizarPendentes();
    const t = setInterval(() => {
      if (filaDe(usuarioAtualId()).length > 0) sincronizarPendentes();
    }, INTERVALO_SINCRONIZACAO);
    return () => {
      pararOuvir();
      window.removeEventListener('online', ficouOnline);
      window.removeEventListener('offline', ficouOffline);
      clearInterval(t);
    };
  }, []);

  const resultado = resultadoDaUltimaSincronizacao();
  useEffect(() => {
    if (!resultado) return undefined;
    const t = setTimeout(esquecerResultado, TEMPO_DO_RESULTADO);
    return () => clearTimeout(t);
  }, [resultado]);

  const fila = filaDe(usuarioId);
  const conflitos = conflitosDe(usuarioId);
  const usandoCache = estaUsandoCache();

  if (online && fila.length === 0 && conflitos.length === 0 && !resultado && !usandoCache) return null;

  return (
    <>
      {(!online || fila.length > 0 || usandoCache) && (
        <div className={`offline ${online ? '' : 'offline-sem-rede'}`} role="status">
          <span className="offline-titulo">{online ? 'Conexão com o servidor instável' : 'Sem conexão'}</span>
          <span className="linha-secundaria">
            {!online && 'Você pode continuar abrindo e avaliando triagens, atualizando cadastros e registrando '
              + 'alergias, vacinas e atendimentos. Tudo fica guardado neste computador. '}
            {usandoCache && 'As listas mostram os últimos dados recebidos e podem estar desatualizadas. '}
          </span>
          {fila.length > 0 && (
            <>
              <span className="etiqueta etiqueta-pendente-sync">
                {fila.length} {fila.length === 1 ? 'registro aguardando' : 'registros aguardando'} sincronização
              </span>
              <button className="botao-link" onClick={() => setAberta((a) => !a)}>
                {aberta ? 'Esconder' : 'Ver pendentes'}
              </button>
              {online && <button className="botao botao-leve" onClick={sincronizarPendentes}>Sincronizar agora</button>}
              {aberta && (
                <ul className="offline-lista">
                  {fila.map((i) => (
                    <li key={i.id} className="offline-item">
                      <span>{i.descricao}</span>
                      <span className="linha-secundaria">feito em {formatarDataHora(i.criadoEm)}</span>
                    </li>
                  ))}
                </ul>
              )}
            </>
          )}
        </div>
      )}

      {resultado && (
        <div className="faixa faixa-ok" role="status">
          Sincronização concluída: {resultado.enviados} {resultado.enviados === 1 ? 'registro enviado' : 'registros enviados'}
          {resultado.recusados > 0 && `, ${resultado.recusados} com conflito (veja abaixo)`}
          {resultado.restantes > 0 && `, ${resultado.restantes} ainda na fila`}.
        </div>
      )}

      {conflitos.length > 0 && (
        <div className="offline offline-conflito" role="alert">
          <span className="offline-titulo">Registros feitos sem conexão que NÃO foram gravados</span>
          <span className="linha-secundaria">
            Nada foi sobrescrito: a primeira alteração salva no servidor é a que vale (RN54).
          </span>
          <ul className="offline-lista">
            {conflitos.map((c) => (
              <li key={c.id} className="offline-item offline-item-conflito">
                <span><strong>{c.descricao}</strong> ({formatarDataHora(c.criadoEm)}): {c.mensagem}</span>
                <button className="botao botao-leve" onClick={() => dispensarConflito(usuarioId, c.id)}>Entendi</button>
              </li>
            ))}
          </ul>
        </div>
      )}
    </>
  );
}
