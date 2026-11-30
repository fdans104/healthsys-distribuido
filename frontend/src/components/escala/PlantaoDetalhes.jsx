import { useState } from 'react';
import { escalaApi } from '../../api.js';
import {
  ROTULO_PERFIL, ROTULO_SETOR_PLANTAO, ROTULO_STATUS_PLANTAO, formatarDataHora,
} from '../../formatos.js';
import { podeEscalar } from '../../permissoes.js';

/** Dados de um plantão e o que a pessoa pode fazer com ele. */
export default function PlantaoDetalhes({ plantao, usuarioLogado, onMudou }) {
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);
  const proprio = plantao.profissionalId === usuarioLogado.id;

  async function executar(acao, mensagem) {
    setEnviando(true);
    setErro('');
    try {
      await acao();
      onMudou(mensagem);
    } catch (e) {
      setErro(e.message);
    } finally {
      setEnviando(false);
    }
  }

  const linhas = [
    ['Profissional', `${plantao.profissionalNome} (${ROTULO_PERFIL[plantao.perfil]})`],
    ['Setor', ROTULO_SETOR_PLANTAO[plantao.setor]],
    ['Quando', `${formatarDataHora(plantao.inicio)} até ${formatarDataHora(plantao.fim)}`],
    ['Situação', ROTULO_STATUS_PLANTAO[plantao.status]],
    plantao.entradaEm && ['Entrada', formatarDataHora(plantao.entradaEm)],
    plantao.saidaEm && ['Saída', formatarDataHora(plantao.saidaEm)],
    plantao.criadoPorNome && ['Escalado por', plantao.criadoPorNome],
  ].filter(Boolean);

  return (
    <>
      <dl className="dados">
        {linhas.map(([rotulo, valor]) => (
          <div className="dados-linha" key={rotulo}><dt>{rotulo}</dt><dd>{valor}</dd></div>
        ))}
      </dl>
      {erro && <p className="erro-geral" role="alert">{erro}</p>}
      <div className="acoes">
        {proprio && (plantao.status === 'PREVISTO' || plantao.status === 'AUSENTE') && (
          <button className="botao" disabled={enviando}
                  onClick={() => executar(() => escalaApi.entrada(plantao.id), 'Entrada registrada.')}>
            Registrar entrada
          </button>
        )}
        {proprio && plantao.status === 'PRESENTE' && (
          <button className="botao" disabled={enviando}
                  onClick={() => executar(() => escalaApi.saida(plantao.id), 'Saída registrada.')}>
            Registrar saída
          </button>
        )}
        {podeEscalar(usuarioLogado.perfil) && plantao.status === 'PREVISTO' && (
          <button className="botao botao-perigo" disabled={enviando}
                  onClick={() => window.confirm(`Remover o plantão de ${plantao.profissionalNome}?`)
                    && executar(() => escalaApi.remover(plantao.id), 'Plantão removido.')}>
            Remover plantão
          </button>
        )}
      </div>
    </>
  );
}
