import { useCallback, useEffect, useState } from 'react';

/**
 * Um quadro da página de relatórios: busca os próprios dados (um serviço fora do ar não derruba os outros)
 * e oferece CSV e impressão. "children" recebe os dados carregados.
 */
export default function Quadro({ id, titulo, nota, periodo, buscar, csv, imprimindo, onImprimir, children }) {
  const [estado, setEstado] = useState({ carregando: true });

  const carregar = useCallback(() => {
    let ativo = true;
    setEstado((atual) => ({ ...atual, carregando: true, erro: '' }));
    buscar(periodo)
      .then((dados) => ativo && setEstado({ dados, carregando: false }))
      .catch((e) => ativo && setEstado({ erro: e.message, carregando: false }));
    return () => { ativo = false; };
  }, [buscar, periodo]);

  useEffect(() => carregar(), [carregar]);

  return (
    <section className={`cartao relatorio ${imprimindo === id ? 'imprimir-este' : ''}`} aria-busy={estado.carregando}>
      <div className="cartao-topo">
        <h2>{titulo}</h2>
        <div className="acoes nao-imprimir">
          <button className="botao botao-leve" disabled={!estado.dados} onClick={() => csv(estado.dados)}>
            Baixar CSV
          </button>
          <button className="botao botao-leve" disabled={!estado.dados} onClick={() => onImprimir(id)}>
            Imprimir / PDF
          </button>
        </div>
      </div>
      {nota && <p className="linha-secundaria">{nota}</p>}
      {estado.erro && (
        <p className="erro-geral" role="alert">
          {estado.erro} <button className="botao-link nao-imprimir" onClick={carregar}>Tentar de novo</button>
        </p>
      )}
      {estado.carregando && !estado.dados && <p className="vazio">Carregando…</p>}
      {estado.dados && <div className={estado.carregando ? 'relatorio-atualizando' : undefined}>{children(estado.dados)}</div>}
    </section>
  );
}
