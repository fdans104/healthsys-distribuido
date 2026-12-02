import { useState } from 'react';
import { pacientesApi, prontuarioApi } from '../api.js';
import useAvisos, { Faixas } from '../hooks/useAvisos.jsx';
import { podeVerAcessos, podeVerAnexos, podeVerClinico, podeVerTriagens } from '../permissoes.js';
import { ROTULO_SEXO, formatarCpf, formatarData } from '../formatos.js';
import FotoPaciente from './FotoPaciente.jsx';
import AbaDados from './ficha/AbaDados.jsx';
import AbaDocumentos from './ficha/AbaDocumentos.jsx';
import AbaHistorico from './ficha/AbaHistorico.jsx';
import AbaAlergias from './ficha/AbaAlergias.jsx';
import AbaVacinas from './ficha/AbaVacinas.jsx';
import AbaAtendimentos from './ficha/AbaAtendimentos.jsx';
import AbaConsultas from './ficha/AbaConsultas.jsx';
import AbaExames from './ficha/AbaExames.jsx';
import AbaMedicamentos from './ficha/AbaMedicamentos.jsx';
import AbaTriagens from './ficha/AbaTriagens.jsx';
import AbaAcessos from './ficha/AbaAcessos.jsx';

// As abas clínicas só existem para médicos e enfermeiros (dado clínico é sigiloso).
const ABAS_CLINICAS = [
  { id: 'historico', rotulo: 'Histórico' },
  { id: 'consultas', rotulo: 'Consultas' },
  { id: 'exames', rotulo: 'Exames' },
  { id: 'medicamentos', rotulo: 'Medicamentos' },
  { id: 'alergias', rotulo: 'Alergias' },
  { id: 'vacinas', rotulo: 'Vacinas' },
  { id: 'atendimentos', rotulo: 'Atendimentos' },
];

/** Ficha do paciente: dados cadastrais e, para médicos e enfermeiros, o prontuário. */
export default function FichaPaciente({ paciente, usuarioLogado, onVoltar, onEditar }) {
  const perfil = usuarioLogado.perfil;
  const verClinico = podeVerClinico(perfil);
  const verAnexos = podeVerAnexos(perfil);
  const abas = [
    { id: 'dados', rotulo: 'Dados' },
    ...(verAnexos ? [{ id: 'documentos', rotulo: 'Documentos' }] : []),
    ...(verClinico ? ABAS_CLINICAS : []),
    ...(podeVerTriagens(perfil) ? [{ id: 'triagens', rotulo: 'Triagens' }] : []),
    ...(podeVerAcessos(perfil) ? [{ id: 'acessos', rotulo: 'Acessos' }] : []),
  ];
  const [aba, setAba] = useState(verClinico ? 'historico' : 'dados');
  const { aviso, erro, setErro, mostrarAviso } = useAvisos();
  const [versaoFoto, setVersaoFoto] = useState(0); // muda quando uma foto nova é enviada
  const [baixando, setBaixando] = useState(''); // qual PDF está sendo gerado

  async function baixarPdf(qual, baixar) {
    setBaixando(qual);
    setErro('');
    try {
      await baixar(paciente.id);
    } catch (e) {
      setErro(e.message);
    } finally {
      setBaixando('');
    }
  }

  function trocarAba(id) {
    setErro('');
    setAba(id);
  }

  // O que cada aba clínica recebe: qual paciente, quem está logado e como avisar a tela.
  const propsAba = { pacienteId: paciente.id, paciente, perfil, mostrarAviso, setErro };

  return (
    <>
      <Faixas aviso={aviso} erro={erro} />

      <main className="ficha">
        <div className="ficha-topo">
          <button className="botao botao-leve" onClick={onVoltar}>← Voltar</button>
          {verAnexos && <FotoPaciente pacienteId={paciente.id} nome={paciente.nome} versao={versaoFoto} />}
          <div className="ficha-titulo">
            <h2>{paciente.nome}</h2>
            <p className="linha-secundaria">
              {[
                paciente.cpf ? `CPF ${formatarCpf(paciente.cpf)}` : null,
                `nasc. ${formatarData(paciente.dataNascimento)}`,
                paciente.idade != null ? `${paciente.idade} anos` : null,
                ROTULO_SEXO[paciente.sexo],
              ].filter(Boolean).join(' · ')}
            </p>
          </div>
          <div className="acoes">
            <button className="botao botao-leve" disabled={baixando !== ''}
                    onClick={() => baixarPdf('ficha', pacientesApi.baixarFicha)}>
              {baixando === 'ficha' ? 'Gerando…' : 'Ficha (PDF)'}
            </button>
            {verClinico && (
              <button className="botao botao-leve" disabled={baixando !== ''}
                      onClick={() => baixarPdf('prontuario', prontuarioApi.baixarPdf)}>
                {baixando === 'prontuario' ? 'Gerando…' : 'Prontuário (PDF)'}
              </button>
            )}
            {onEditar && (
              <button className="botao" onClick={() => onEditar(paciente)}>Editar dados</button>
            )}
          </div>
        </div>

        <nav className="abas abas-ficha" aria-label="Seções da ficha">
          {abas.map((a) => (
            <button
              key={a.id}
              className={`aba ${aba === a.id ? 'aba-ativa' : ''}`}
              aria-current={aba === a.id ? 'page' : undefined}
              onClick={() => trocarAba(a.id)}
            >
              {a.rotulo}
            </button>
          ))}
        </nav>

        <section className="cartao">
          {aba === 'dados' && <AbaDados paciente={paciente} verClinico={verClinico} />}
          {aba === 'documentos' && (
            <AbaDocumentos {...propsAba} onFotoEnviada={() => setVersaoFoto((v) => v + 1)} />
          )}
          {aba === 'historico' && <AbaHistorico {...propsAba} />}
          {aba === 'alergias' && <AbaAlergias {...propsAba} />}
          {aba === 'vacinas' && <AbaVacinas {...propsAba} />}
          {aba === 'atendimentos' && <AbaAtendimentos {...propsAba} />}
          {aba === 'consultas' && <AbaConsultas {...propsAba} />}
          {aba === 'exames' && <AbaExames {...propsAba} />}
          {aba === 'medicamentos' && <AbaMedicamentos {...propsAba} />}
          {aba === 'triagens' && <AbaTriagens {...propsAba} />}
          {aba === 'acessos' && <AbaAcessos {...propsAba} />}
        </section>
      </main>
    </>
  );
}
