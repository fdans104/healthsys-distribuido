import { useCallback, useEffect, useState } from 'react';
import { escalaApi } from '../../api.js';
import { ROTULO_SETOR_PLANTAO, ROTULO_STATUS_PLANTAO, formatarDataHora, hojeIso } from '../../formatos.js';

/** Início do médico e do enfermeiro: os plantões de hoje, com o botão de entrada ou saída. */
export default function MeuPlantao({ usuarioLogado }) {
  const [plantoes, setPlantoes] = useState(null);
  const [erro, setErro] = useState('');

  const carregar = useCallback(async () => {
    try {
      setPlantoes(await escalaApi.plantoes({
        inicio: `${hojeIso()}T00:00:00`,
        fim: `${hojeIso()}T23:59:59`,
        profissionalId: usuarioLogado.id,
      }));
    } catch (e) {
      setErro(e.message);
    }
  }, [usuarioLogado.id]);

  useEffect(() => {
    carregar();
  }, [carregar]);

  async function registrar(acao) {
    setErro('');
    try {
      await acao();
    } catch (e) {
      setErro(e.message);
    }
    await carregar();
  }

  return (
    <section className="cartao">
      <h2>Meu plantão de hoje</h2>
      {erro && <p className="erro-geral" role="alert">{erro}</p>}
      {plantoes && plantoes.length === 0 && <p className="vazio">Você não está escalado(a) para hoje.</p>}
      <ul className="registros">
        {(plantoes ?? []).map((p) => (
          <li key={p.id} className="registro">
            <div className="registro-topo">
              <span className="registro-titulo">{ROTULO_SETOR_PLANTAO[p.setor]}</span>
              <span className="linha-secundaria">{ROTULO_STATUS_PLANTAO[p.status]}</span>
            </div>
            <p className="linha-secundaria">{formatarDataHora(p.inicio)} até {formatarDataHora(p.fim)}</p>
            <div className="acoes acoes-cartao">
              {(p.status === 'PREVISTO' || p.status === 'AUSENTE') && (
                <button className="botao" onClick={() => registrar(() => escalaApi.entrada(p.id))}>
                  Registrar entrada
                </button>
              )}
              {p.status === 'PRESENTE' && (
                <button className="botao" onClick={() => registrar(() => escalaApi.saida(p.id))}>
                  Registrar saída
                </button>
              )}
            </div>
          </li>
        ))}
      </ul>
    </section>
  );
}
