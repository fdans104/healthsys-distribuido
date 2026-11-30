import { Suspense, lazy, useEffect, useState } from 'react';
import { definirAoSessaoExpirar, sessao } from './api.js';
import { ROTULO_PERFIL } from './formatos.js';
import {
  podeGerenciarUsuarios, podeVerAgenda, podeVerLeitos, podeVerRelatorios, podeVerTriagens, recebeNotificacoes,
} from './permissoes.js';
import ContaPorLink, { ROTAS_DA_CONTA } from './components/ContaPorLink.jsx';
import Login from './components/Login.jsx';
import Notificacoes from './components/Notificacoes.jsx';
import InicioPagina from './paginas/InicioPagina.jsx';
import LeitosPagina from './paginas/LeitosPagina.jsx';
import PacientesPagina from './paginas/PacientesPagina.jsx';
import TriagemPagina from './paginas/TriagemPagina.jsx';
import UsuariosPagina from './paginas/UsuariosPagina.jsx';

// O calendário é a parte mais pesada da tela: só é baixado por quem abre a agenda.
const AgendaPagina = lazy(() => import('./paginas/AgendaPagina.jsx'));
const EscalaPagina = lazy(() => import('./paginas/EscalaPagina.jsx'));
// Os gráficos também só são baixados por quem abre os relatórios.
const RelatoriosPagina = lazy(() => import('./paginas/RelatoriosPagina.jsx'));

/** Seções do menu. Cada perfil vê só as suas (ver permissoes.js). */
function secoesDoPerfil(perfil) {
  return [
    { id: 'inicio', rotulo: 'Início' },
    { id: 'pacientes', rotulo: 'Pacientes' },
    podeVerTriagens(perfil) && { id: 'triagem', rotulo: 'Triagem' },
    podeVerAgenda(perfil) && { id: 'agenda', rotulo: 'Agenda' },
    { id: 'escala', rotulo: 'Escala' },
    podeVerLeitos(perfil) && { id: 'leitos', rotulo: 'Leitos' },
    podeVerRelatorios(perfil) && { id: 'relatorios', rotulo: 'Relatórios' },
    podeGerenciarUsuarios(perfil) && { id: 'usuarios', rotulo: 'Usuários' },
  ].filter(Boolean);
}

export default function App() {
  const [usuario, setUsuario] = useState(() => sessao.obter()?.usuario ?? null);
  const [aba, setAba] = useState('inicio');
  const [avisoSessao, setAvisoSessao] = useState('');
  // Links de e-mail (confirmar conta, redefinir senha) abrem direto no caminho, ex.: /redefinir-senha?token=...
  const [caminho, setCaminho] = useState(() => window.location.pathname);

  // Se o servidor recusar o token (expirado/inválido), volta para a tela de login.
  useEffect(() => {
    definirAoSessaoExpirar(() => {
      setUsuario(null);
      setAvisoSessao('Sua sessão expirou. Faça login novamente.');
    });
  }, []);

  function entrar(resposta) {
    sessao.salvar(resposta);
    setUsuario(resposta.usuario);
    setAba('inicio');
    setAvisoSessao('');
  }

  function sair() {
    sessao.limpar();
    setUsuario(null);
  }

  if (ROTAS_DA_CONTA.includes(caminho)) {
    return (
      <ContaPorLink caminho={caminho} onConcluir={() => {
        window.history.replaceState(null, '', '/'); // tira o token da barra de endereço
        setCaminho('/');
      }} />
    );
  }

  if (!usuario) {
    return (
      <>
        {avisoSessao && <div className="faixa faixa-erro faixa-flutuante" role="alert">{avisoSessao}</div>}
        <Login onEntrar={entrar} />
      </>
    );
  }

  const secoes = secoesDoPerfil(usuario.perfil);
  const abaAtual = secoes.some((s) => s.id === aba) ? aba : 'inicio';

  return (
    <div className="pagina">
      <header className="topo">
        <h1>HealthSys</h1>

        <nav className="abas" aria-label="Seções">
          {secoes.map((s) => (
            <button key={s.id}
                    className={`aba ${abaAtual === s.id ? 'aba-ativa' : ''}`}
                    aria-current={abaAtual === s.id ? 'page' : undefined}
                    onClick={() => setAba(s.id)}>
              {s.rotulo}
            </button>
          ))}
        </nav>

        <div className="sessao">
          {recebeNotificacoes(usuario.perfil) && <Notificacoes key={usuario.id} irPara={setAba} />}
          {usuario.unidadeNome && (
            <span className="etiqueta etiqueta-unidade" title="Sua unidade">{usuario.unidadeNome}</span>
          )}
          <span className="sessao-nome">{usuario.nome}</span>
          <span className={`etiqueta etiqueta-${usuario.perfil.toLowerCase()}`}>
            {ROTULO_PERFIL[usuario.perfil] ?? usuario.perfil}
          </span>
          <button className="botao botao-leve" onClick={sair}>Sair</button>
        </div>
      </header>

      {abaAtual === 'inicio' && <InicioPagina usuarioLogado={usuario} irPara={setAba} />}
      {abaAtual === 'pacientes' && <PacientesPagina usuarioLogado={usuario} />}
      {abaAtual === 'triagem' && <TriagemPagina usuarioLogado={usuario} />}
      {abaAtual === 'agenda' && (
        <Suspense fallback={<p className="vazio">Carregando a agenda…</p>}>
          <AgendaPagina usuarioLogado={usuario} />
        </Suspense>
      )}
      {abaAtual === 'escala' && (
        <Suspense fallback={<p className="vazio">Carregando a escala…</p>}>
          <EscalaPagina usuarioLogado={usuario} />
        </Suspense>
      )}
      {abaAtual === 'leitos' && <LeitosPagina usuarioLogado={usuario} />}
      {abaAtual === 'relatorios' && (
        <Suspense fallback={<p className="vazio">Carregando os relatórios…</p>}>
          <RelatoriosPagina usuarioLogado={usuario} />
        </Suspense>
      )}
      {abaAtual === 'usuarios' && <UsuariosPagina usuarioLogado={usuario} />}
    </div>
  );
}
