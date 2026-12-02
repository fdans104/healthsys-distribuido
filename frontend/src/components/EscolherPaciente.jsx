import { useEffect, useState } from 'react';
import { pacientesApi } from '../api.js';
import { formatarCpf } from '../formatos.js';
import Campo from './Campo.jsx';

/**
 * Escolha do paciente pela busca por nome ou CPF (usada na triagem e na agenda).
 * Com "fixo", o paciente já vem escolhido (ex.: aberto pela ficha) e não pode ser trocado.
 */
export default function EscolherPaciente({ paciente, aoEscolher, fixo = false, erro, aoFalhar }) {
  const [busca, setBusca] = useState('');
  const [resultados, setResultados] = useState([]);

  useEffect(() => {
    if (paciente || busca.trim().length < 2) {
      setResultados([]);
      return undefined;
    }
    let ativo = true;
    const t = setTimeout(() => {
      pacientesApi.listar(busca, { tamanho: 6 })
        .then((pagina) => { if (ativo) setResultados(pagina.conteudo); })
        .catch((e) => { if (ativo) aoFalhar(e.message); });
    }, 300);
    return () => { ativo = false; clearTimeout(t); };
  }, [busca, paciente]);

  if (paciente) {
    return (
      <>
        <div className="escolhido">
          <div>
            <strong>{paciente.nome}</strong>
            {paciente.cpf && <div className="linha-secundaria">CPF {formatarCpf(paciente.cpf)}</div>}
          </div>
          {!fixo && (
            <button type="button" className="botao botao-leve" onClick={() => aoEscolher(null)}>Trocar</button>
          )}
        </div>
        {erro && <p className="erro-geral">{erro}</p>}
      </>
    );
  }

  return (
    <Campo rotulo="Paciente" erro={erro}>
      <input value={busca} onChange={(e) => setBusca(e.target.value)} placeholder="Digite o nome ou o CPF completo" autoFocus />
      {resultados.length > 0 && (
        <ul className="sugestoes">
          {resultados.map((p) => (
            <li key={p.id}>
              <button type="button" onClick={() => aoEscolher(p)}>
                {p.nome} <span className="linha-secundaria">{p.cpf ? `· CPF ${formatarCpf(p.cpf)}` : ''}</span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </Campo>
  );
}
