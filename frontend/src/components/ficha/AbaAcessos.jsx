import { useEffect, useState } from 'react';
import { acessosApi } from '../../api.js';
import { ROTULO_PERFIL, formatarDataHora } from '../../formatos.js';

const ROTULO_RECURSO = {
  DADOS_CADASTRAIS: 'Dados cadastrais',
  FICHA_CLINICA: 'Ficha clínica',
  FICHA_PDF: 'Ficha (PDF)',
  FOTO: 'Foto',
  DOCUMENTOS: 'Documentos',
  PRONTUARIO: 'Prontuário',
  PRONTUARIO_PDF: 'Prontuário (PDF)',
};

function resultado(a) {
  if (a.negado) return <span className="etiqueta etiqueta-inativo">Bloqueado</span>;
  if (a.status >= 400) return <span className="linha-secundaria">Erro {a.status}</span>;
  return <span className="linha-secundaria">Permitido</span>;
}

/**
 * LGPD: quem abriu os dados deste paciente, quando, e se o acesso foi permitido. Só para o administrador.
 * Cada serviço registra os acessos aos dados que ele guarda: a tela junta o registro do patient-service
 * (cadastro, ficha clínica, documentos) com o do record-service (prontuário).
 */
export default function AbaAcessos({ pacienteId, setErro }) {
  const [itens, setItens] = useState([]);
  const [carregando, setCarregando] = useState(true);
  const [aviso, setAviso] = useState('');
  const [soBloqueados, setSoBloqueados] = useState(false);

  async function carregar() {
    setCarregando(true);
    setAviso('');
    const [cadastro, prontuario] = await Promise.allSettled([
      acessosApi.doCadastro(pacienteId),
      acessosApi.doProntuario(pacienteId),
    ]);
    const juntos = [cadastro, prontuario]
      .filter((r) => r.status === 'fulfilled')
      .flatMap((r) => r.value)
      .sort((a, b) => (a.acessadoEm < b.acessadoEm ? 1 : -1));
    setItens(juntos);
    if (cadastro.status === 'rejected' && prontuario.status === 'rejected') {
      setErro(cadastro.reason.message);
    } else if (cadastro.status === 'rejected' || prontuario.status === 'rejected') {
      // Um serviço fora do ar não esconde o registro do outro.
      setAviso(cadastro.status === 'rejected'
        ? 'O registro do cadastro está indisponível agora; mostrando só os acessos ao prontuário.'
        : 'O registro do prontuário está indisponível agora; mostrando só os acessos ao cadastro.');
    }
    setCarregando(false);
  }

  useEffect(() => {
    carregar();
  }, [pacienteId]);

  const visiveis = soBloqueados ? itens.filter((a) => a.negado) : itens;
  const bloqueados = itens.filter((a) => a.negado).length;

  return (
    <>
      <h3 className="titulo-aba">Registro de acessos</h3>
      <p className="nota">
        Toda vez que alguém abre o cadastro, a ficha clínica, os documentos ou o prontuário deste paciente,
        fica registrado quem foi, quando e se o acesso foi permitido (LGPD). Tentativas bloqueadas também aparecem.
      </p>
      <div className="acoes form-ficha">
        <button className="botao botao-leve" onClick={carregar} disabled={carregando}>
          {carregando ? 'Carregando…' : 'Atualizar'}
        </button>
        <label>
          <input type="checkbox" checked={soBloqueados} onChange={(e) => setSoBloqueados(e.target.checked)} />
          {' '}Só bloqueados ({bloqueados})
        </label>
      </div>
      {aviso && <p className="nota">{aviso}</p>}

      {carregando && itens.length === 0 && <p className="vazio">Carregando…</p>}
      {!carregando && visiveis.length === 0 && <p className="vazio">Nenhum acesso registrado.</p>}
      {visiveis.length > 0 && (
        <div className="tabela-rolagem">
          <table className="tabela tabela-usuarios">
            <thead>
              <tr>
                <th>Quando</th>
                <th>Quem</th>
                <th>O quê</th>
                <th>Resultado</th>
                <th>Origem</th>
              </tr>
            </thead>
            <tbody>
              {visiveis.map((a) => (
                <tr key={`${a.servico}-${a.id}`}>
                  <td className="num">{formatarDataHora(a.acessadoEm)}</td>
                  <td>
                    {a.usuarioNome ?? `Usuário ${a.usuarioId ?? '?'}`}
                    <div className="linha-secundaria">{ROTULO_PERFIL[a.usuarioPerfil] ?? a.usuarioPerfil}</div>
                  </td>
                  <td>{ROTULO_RECURSO[a.recurso] ?? a.recurso}</td>
                  <td>{resultado(a)}</td>
                  <td className="linha-secundaria num">{a.ip ?? '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
