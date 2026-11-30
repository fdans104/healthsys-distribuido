import { useEffect, useState } from 'react';
import { authApi, unidadesApi, usuariosApi } from '../api.js';
import { ROTULO_PERFIL } from '../formatos.js';
import useAvisos, { Faixas } from '../hooks/useAvisos.jsx';
import UsuarioForm from '../components/UsuarioForm.jsx';
import UsuarioLista from '../components/UsuarioLista.jsx';
import UnidadesCartao from '../components/UnidadesCartao.jsx';

/** Gestão de usuários do sistema (somente ADMIN). */
export default function UsuariosPagina({ usuarioLogado }) {
  const [usuarios, setUsuarios] = useState([]);
  const [unidades, setUnidades] = useState([]);
  const [carregando, setCarregando] = useState(true);
  const [emEdicao, setEmEdicao] = useState(null); // usuário sendo editado, ou null = novo
  const [versaoForm, setVersaoForm] = useState(0); // muda a cada salvamento para o formulário voltar limpo
  const [busca, setBusca] = useState('');
  const [perfilFiltro, setPerfilFiltro] = useState('');
  const { aviso, erro, setErro, mostrarAviso } = useAvisos();

  async function carregar() {
    setCarregando(true);
    try {
      setUsuarios(await usuariosApi.listar());
      setErro('');
    } catch (e) {
      setErro(e.message);
    } finally {
      setCarregando(false);
    }
  }

  async function carregarUnidades() {
    try {
      setUnidades(await unidadesApi.listar());
    } catch (e) {
      setErro(e.message);
    }
  }

  useEffect(() => {
    carregar();
    carregarUnidades();
  }, []);

  async function aoMudarUnidades(mensagem) {
    mostrarAviso(mensagem);
    await Promise.all([carregarUnidades(), carregar()]);
  }

  async function aoSalvar(usuario, foiEdicao) {
    setEmEdicao(null);
    setVersaoForm((v) => v + 1);
    if (!foiEdicao) {
      mostrarAviso(`${usuario.nome} foi cadastrado. Enviamos um e-mail de confirmação para ${usuario.email}.`);
    } else if (!usuario.emailVerificado) {
      mostrarAviso(`${usuario.nome} foi atualizado. O novo e-mail precisa ser confirmado pelo link enviado.`);
    } else {
      mostrarAviso(`${usuario.nome} foi atualizado.`);
    }
    await carregar();
  }

  async function aoReenviar(usuario) {
    try {
      await authApi.reenviarVerificacao(usuario.email);
      mostrarAviso(`Link de confirmação reenviado para ${usuario.email}.`);
    } catch (e) {
      setErro(e.message);
    }
  }

  async function aoDefinirAtivo(usuario, ativo) {
    if (!ativo && !window.confirm(`Desativar ${usuario.nome}? A pessoa não conseguirá mais entrar no sistema.`)) return;
    try {
      const salvo = await usuariosApi.definirAtivo(usuario.id, ativo);
      if (emEdicao?.id === usuario.id) setEmEdicao(salvo);
      mostrarAviso(`${usuario.nome} foi ${ativo ? 'reativado' : 'desativado'}.`);
      await carregar();
    } catch (e) {
      setErro(e.message);
    }
  }

  async function aoExcluir(usuario) {
    const profissional = usuario.perfil === 'MEDICO' || usuario.perfil === 'ENFERMEIRO';
    const pergunta = profissional
      ? `Excluir o usuário ${usuario.nome}? Se essa pessoa já atendeu pacientes, prefira "Desativar".`
      : `Excluir o usuário ${usuario.nome}?`;
    if (!window.confirm(pergunta)) return;
    try {
      await usuariosApi.remover(usuario.id);
      if (emEdicao?.id === usuario.id) setEmEdicao(null);
      mostrarAviso(`${usuario.nome} foi excluído.`);
      await carregar();
    } catch (e) {
      setErro(e.message);
    }
  }

  // Filtro na própria tela: por nome, e-mail, registro ou especialidade, e por perfil.
  const termo = busca.trim().toLowerCase();
  const visiveis = usuarios.filter((u) =>
    (!perfilFiltro || u.perfil === perfilFiltro)
    && (!termo || [u.nome, u.email, u.registroProfissional, u.especialidade]
      .some((v) => v?.toLowerCase().includes(termo))));

  return (
    <>
      <Faixas aviso={aviso} erro={erro} />

      <main className="conteudo">
        <section className="cartao">
          <UsuarioForm
            key={`${emEdicao?.id ?? 'novo'}-${versaoForm}`}
            usuario={emEdicao}
            unidades={unidades}
            onSalvo={aoSalvar}
            onCancelar={() => setEmEdicao(null)}
          />
        </section>

        <section className="cartao">
          <div className="cartao-topo">
            <h2>Usuários cadastrados</h2>
            <button className="botao botao-leve" onClick={carregar}>Atualizar</button>
          </div>
          <div className="filtros-linha">
            <input className="busca" type="search" value={busca} onChange={(e) => setBusca(e.target.value)}
                   placeholder="Buscar por nome, e-mail, CRM/COREN ou especialidade" aria-label="Buscar usuários" />
            <select className="busca" value={perfilFiltro} onChange={(e) => setPerfilFiltro(e.target.value)}
                    aria-label="Filtrar por perfil">
              <option value="">Todos os perfis</option>
              {Object.entries(ROTULO_PERFIL).map(([valor, rotulo]) => <option key={valor} value={valor}>{rotulo}</option>)}
            </select>
          </div>
          <UsuarioLista
            usuarios={visiveis}
            carregando={carregando}
            idLogado={usuarioLogado.id}
            onEditar={setEmEdicao}
            onExcluir={aoExcluir}
            onReenviar={aoReenviar}
            onDefinirAtivo={aoDefinirAtivo}
          />
        </section>
      </main>

      <div className="abaixo">
        <UnidadesCartao unidades={unidades} onMudou={aoMudarUnidades} onErro={setErro} />
      </div>
    </>
  );
}
