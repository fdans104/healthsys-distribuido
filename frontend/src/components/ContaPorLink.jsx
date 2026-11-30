import { useEffect, useRef, useState } from 'react';
import { authApi } from '../api.js';

/** Caminhos abertos pelos links enviados por e-mail (o nginx entrega o index.html para qualquer caminho). */
export const ROTAS_DA_CONTA = ['/verificar-email', '/redefinir-senha'];

/**
 * Telas abertas pelo link do e-mail, sem precisar estar logado:
 * - /verificar-email?token=...  confirma o e-mail e libera o login;
 * - /redefinir-senha?token=...  cria uma nova senha.
 */
export default function ContaPorLink({ caminho, onConcluir }) {
  const token = new URLSearchParams(window.location.search).get('token') || '';
  return (
    <div className="login-pagina">
      <div className="cartao login-cartao">
        <h1 className="login-marca">HealthSys</h1>
        {caminho === '/verificar-email'
          ? <VerificarEmail token={token} onConcluir={onConcluir} />
          : <RedefinirSenha token={token} onConcluir={onConcluir} />}
      </div>
    </div>
  );
}

function VerificarEmail({ token, onConcluir }) {
  const [estado, setEstado] = useState('enviando'); // 'enviando' | 'ok' | 'erro'
  const [erro, setErro] = useState('');
  const jaEnviou = useRef(false);

  useEffect(() => {
    // O token só vale uma vez: evita a segunda chamada do React.StrictMode em desenvolvimento.
    if (jaEnviou.current) return;
    jaEnviou.current = true;
    authApi.verificarEmail(token)
      .then(() => setEstado('ok'))
      .catch((e) => { setErro(e.message); setEstado('erro'); });
  }, [token]);

  return (
    <>
      {estado === 'enviando' && <p className="login-subtitulo">Confirmando o seu e-mail…</p>}
      {estado === 'ok' && <p className="aviso-geral" role="status">E-mail confirmado! Agora você já pode entrar.</p>}
      {estado === 'erro' && (
        <p className="erro-geral" role="alert">
          {erro} Na tela de login, tente entrar e use "Reenviar e-mail de confirmação".
        </p>
      )}
      {estado !== 'enviando' && (
        <button className="botao botao-largo" onClick={onConcluir}>Ir para o login</button>
      )}
    </>
  );
}

function RedefinirSenha({ token, onConcluir }) {
  const [novaSenha, setNovaSenha] = useState('');
  const [confirmacao, setConfirmacao] = useState('');
  const [errosCampo, setErrosCampo] = useState({});
  const [erro, setErro] = useState('');
  const [concluido, setConcluido] = useState(false);
  const [enviando, setEnviando] = useState(false);

  async function enviar(e) {
    e.preventDefault();
    setErro('');
    setErrosCampo({});
    if (novaSenha !== confirmacao) {
      setErrosCampo({ confirmacao: 'As senhas não conferem' });
      return;
    }
    setEnviando(true);
    try {
      await authApi.redefinirSenha(token, novaSenha);
      setConcluido(true);
    } catch (err) {
      setErrosCampo(err.campos || {});
      setErro(err.message);
    } finally {
      setEnviando(false);
    }
  }

  if (concluido) {
    return (
      <>
        <p className="aviso-geral" role="status">Senha alterada! Entre com a nova senha.</p>
        <button className="botao botao-largo" onClick={onConcluir}>Ir para o login</button>
      </>
    );
  }

  return (
    <form onSubmit={enviar} noValidate>
      <p className="login-subtitulo">Crie uma nova senha (de 8 a 72 caracteres).</p>

      <label className={`campo ${errosCampo.novaSenha ? 'campo-com-erro' : ''}`}>
        <span>Nova senha</span>
        <input type="password" value={novaSenha} onChange={(e) => setNovaSenha(e.target.value)}
               autoComplete="new-password" autoFocus />
        {errosCampo.novaSenha && <small>{errosCampo.novaSenha}</small>}
      </label>

      <label className={`campo ${errosCampo.confirmacao ? 'campo-com-erro' : ''}`}>
        <span>Repita a nova senha</span>
        <input type="password" value={confirmacao} onChange={(e) => setConfirmacao(e.target.value)}
               autoComplete="new-password" />
        {errosCampo.confirmacao && <small>{errosCampo.confirmacao}</small>}
      </label>

      {erro && <p className="erro-geral" role="alert">{erro}</p>}

      <button className="botao botao-largo" type="submit" disabled={enviando}>
        {enviando ? 'Salvando…' : 'Salvar nova senha'}
      </button>
      <button type="button" className="link-botao login-link" onClick={onConcluir}>Voltar para o login</button>
    </form>
  );
}
