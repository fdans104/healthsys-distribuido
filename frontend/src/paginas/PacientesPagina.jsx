import { useEffect, useRef, useState } from 'react';
import { pacientesApi } from '../api.js';
import useAvisos, { Faixas } from '../hooks/useAvisos.jsx';
import { podeCadastrarPaciente, podeExcluirPaciente } from '../permissoes.js';
import Modal from '../components/Modal.jsx';
import PacienteForm from '../components/PacienteForm.jsx';
import PacienteLista from '../components/PacienteLista.jsx';
import Paginacao from '../components/Paginacao.jsx';
import FichaPaciente from '../components/FichaPaciente.jsx';

const POR_PAGINA = 20;

/**
 * Tela de pacientes.
 * - Todos os perfis buscam pacientes e abrem a ficha.
 * - Só a recepção cadastra e edita os dados cadastrais (em uma janela por cima da lista).
 * - Só o administrador exclui (e o servidor recusa se o paciente já tiver prontuário).
 */
export default function PacientesPagina({ usuarioLogado }) {
  const [resultado, setResultado] = useState({ conteudo: [], pagina: 0, totalElementos: 0, totalPaginas: 0 });
  const [carregando, setCarregando] = useState(true);
  const [exportando, setExportando] = useState(false);
  const [busca, setBusca] = useState(''); // o que está digitado
  const [consulta, setConsulta] = useState({ termo: '', pagina: 0 }); // o que a lista está mostrando
  const [formulario, setFormulario] = useState(null); // null = fechado; { paciente: null } = novo; { paciente } = edição
  const [fichaAberta, setFichaAberta] = useState(null); // paciente cuja ficha está aberta, ou null = lista
  const { aviso, erro, setErro, mostrarAviso } = useAvisos();
  const ultimaBusca = useRef(0);

  const perfil = usuarioLogado.perfil;
  const podeCadastrar = podeCadastrarPaciente(perfil);
  const podeExcluir = podeExcluirPaciente(perfil);

  async function carregar({ termo, pagina } = consulta) {
    const id = ++ultimaBusca.current; // descarta respostas de buscas antigas que cheguem atrasadas
    setCarregando(true);
    try {
      const resposta = await pacientesApi.listar(termo, { pagina, tamanho: POR_PAGINA });
      if (id !== ultimaBusca.current) return;
      // Excluiu o último da página: volta para a última que ainda existe.
      if (resposta.conteudo.length === 0 && pagina > 0) {
        setConsulta({ termo, pagina: Math.max(resposta.totalPaginas - 1, 0) });
        return;
      }
      setResultado(resposta);
      setErro('');
    } catch (e) {
      if (id === ultimaBusca.current) setErro(e.message);
    } finally {
      if (id === ultimaBusca.current) setCarregando(false);
    }
  }

  // Carrega ao abrir e sempre que mudar a busca ou a página.
  useEffect(() => {
    carregar(consulta);
  }, [consulta]);

  // Busca enquanto digita, esperando 300 ms de pausa para não disparar uma requisição por tecla.
  // Uma busca nova sempre começa na primeira página.
  useEffect(() => {
    const t = setTimeout(() => {
      const termo = busca.trim();
      setConsulta((atual) => (atual.termo === termo ? atual : { termo, pagina: 0 }));
    }, 300);
    return () => clearTimeout(t);
  }, [busca]);

  async function exportar() {
    setExportando(true);
    setErro('');
    try {
      await pacientesApi.exportarCsv(busca);
      mostrarAviso('Arquivo pacientes.csv gerado.');
    } catch (e) {
      setErro(e.message);
    } finally {
      setExportando(false);
    }
  }

  async function aoSalvar(paciente, foiEdicao, erroNaFoto) {
    setFormulario(null);
    if (paciente.pendenteSincronizacao) {
      mostrarAviso(`Sem conexão: os dados de ${paciente.nome} foram guardados e serão enviados quando a conexão voltar.`);
    } else {
      mostrarAviso(foiEdicao ? `${paciente.nome} foi atualizado.` : `${paciente.nome} foi cadastrado.`);
    }
    await carregar();
    if (erroNaFoto) setErro(erroNaFoto); // depois de carregar(), que limpa a faixa de erro
  }

  // RN54: alguém salvou este paciente antes. Fecha a edição, recarrega a lista (versão mais recente)
  // e só então mostra o aviso, porque carregar() limpa a faixa de erro quando termina.
  async function aoConflito(mensagem) {
    setFormulario(null);
    await carregar();
    setErro(mensagem);
  }

  async function aoExcluir(paciente) {
    if (!window.confirm(`Excluir o paciente ${paciente.nome}? Essa ação não pode ser desfeita.`)) return;
    try {
      await pacientesApi.remover(paciente.id);
      mostrarAviso(`${paciente.nome} foi excluído.`);
      await carregar();
    } catch (e) {
      setErro(e.message);
    }
  }

  function editarPelaFicha(paciente) {
    setFichaAberta(null);
    setFormulario({ paciente });
  }

  if (fichaAberta) {
    return (
      <FichaPaciente
        paciente={fichaAberta}
        usuarioLogado={usuarioLogado}
        onVoltar={() => { setFichaAberta(null); carregar(); }}
        onEditar={podeCadastrar ? editarPelaFicha : null}
      />
    );
  }

  return (
    <>
      <Faixas aviso={aviso} erro={erro} />

      <main className="conteudo conteudo-unico">
        <section className="cartao">
          <div className="cartao-topo">
            <h2>Pacientes</h2>
            <div className="acoes">
              <button className="botao botao-leve" onClick={() => carregar()}>Atualizar</button>
              <button className="botao botao-leve" onClick={exportar} disabled={exportando}>
                {exportando ? 'Exportando…' : 'Exportar CSV'}
              </button>
              {podeCadastrar && (
                <button className="botao" onClick={() => setFormulario({ paciente: null })}>+ Novo paciente</button>
              )}
            </div>
          </div>
          <input
            className="busca"
            type="search"
            value={busca}
            onChange={(e) => setBusca(e.target.value)}
            placeholder="Buscar por nome ou CPF completo"
            aria-label="Buscar pacientes por nome ou pelo CPF completo"
          />
          <PacienteLista
            pacientes={resultado.conteudo}
            carregando={carregando}
            buscando={consulta.termo !== ''}
            podeEditar={podeCadastrar}
            podeExcluir={podeExcluir}
            onAbrirFicha={setFichaAberta}
            onEditar={(p) => setFormulario({ paciente: p })}
            onExcluir={aoExcluir}
          />
          <Paginacao
            pagina={resultado.pagina}
            totalPaginas={resultado.totalPaginas}
            total={resultado.totalElementos}
            carregando={carregando}
            onMudar={(pagina) => setConsulta((atual) => ({ ...atual, pagina }))}
          />
        </section>
      </main>

      {formulario && (
        <Modal
          titulo={formulario.paciente ? `Editar paciente #${formulario.paciente.id}` : 'Novo paciente'}
          aoFechar={() => setFormulario(null)}
        >
          <PacienteForm
            paciente={formulario.paciente}
            mostrarTitulo={false}
            onSalvo={aoSalvar}
            onCancelar={() => setFormulario(null)}
            onConflito={aoConflito}
          />
        </Modal>
      )}
    </>
  );
}
