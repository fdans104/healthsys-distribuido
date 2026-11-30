import { useState } from 'react';
import { authApi } from '../api.js';

/**
 * Tela de login: troca e-mail e senha por um token JWT (POST /api/v1/auth/login).
 * Também abre o "Esqueci minha senha" e oferece o reenvio do link para quem ainda não confirmou o e-mail.
 */
export default function Login({ onEntrar }) {
  const [modo, setModo] = useState('entrar'); // 'entrar' | 'esqueci'
  const [email, setEmail] = useState('');
  const [senha, setSenha] = useState('');
  const [errosCampo, setErrosCampo] = useState({});
  const [erro, setErro] = useState('');
  const [aviso, setAviso] = useState('');
  const [emailPendente, setEmailPendente] = useState(false);
  const [enviando, setEnviando] = useState(false);

  function limparMensagens() {
    setErro('');
    setAviso('');
    setErrosCampo({});
    setEmailPendente(false);
  }

  function trocarModo(novo) {
    limparMensagens();
    setModo(novo);
  }

  async function entrar(e) {
    e.preventDefault();
    setEnviando(true);
    limparMensagens();
    try {
      onEntrar(await authApi.login(email, senha));
    } catch (err) {
      setErrosCampo(err.campos || {});
      setErro(err.message);
      setEmailPendente(err.codigo === 'EMAIL_NAO_VERIFICADO');
      setEnviando(false);
    }
  }

  async function pedirLink(e) {
    e.preventDefault();
    setEnviando(true);
    limparMensagens();
    try {
      const resp = await authApi.esqueciSenha(email);
      setAviso(resp?.mensagem || 'Se houver uma conta com esse e-mail, enviamos um link para ele.');
    } catch (err) {
      setErrosCampo(err.campos || {});
      setErro(err.message);
    } finally {
      setEnviando(false);
    }
  }

  async function reenviarConfirmacao() {
    setEnviando(true);
    try {
      await authApi.reenviarVerificacao(email);
      setErro('');
      setEmailPendente(false);
      setAviso('Enviamos um novo link de confirmação. Confira a sua caixa de entrada.');
    } catch (err) {
      setErro(err.message);
    } finally {
      setEnviando(false);
    }
  }

  const campoEmail = (
    <label className={`campo ${errosCampo.email ? 'campo-com-erro' : ''}`}>
      <span>E-mail</span>
      <input type="email" value={email} onChange={(e) => setEmail(e.target.value)}
             autoComplete="username" autoFocus placeholder="voce@hospital.com" />
      {errosCampo.email && <small>{errosCampo.email}</small>}
    </label>
  );

  return (
    <div className="login-pagina">
      {modo === 'entrar' ? (
        <form className="cartao login-cartao" onSubmit={entrar} noValidate>
          <h1 className="login-marca">HealthSys</h1>
          <p className="login-subtitulo">Entre com sua conta para continuar</p>

          {campoEmail}

          <label className={`campo ${errosCampo.senha ? 'campo-com-erro' : ''}`}>
            <span>Senha</span>
            <input type="password" value={senha} onChange={(e) => setSenha(e.target.value)}
                   autoComplete="current-password" />
            {errosCampo.senha && <small>{errosCampo.senha}</small>}
          </label>

          {erro && <p className="erro-geral" role="alert">{erro}</p>}
          {emailPendente && (
            <button type="button" className="botao botao-leve botao-largo login-acao" onClick={reenviarConfirmacao}
                    disabled={enviando}>
              Reenviar e-mail de confirmação
            </button>
          )}
          {aviso && <p className="aviso-geral" role="status">{aviso}</p>}

          <button className="botao botao-largo" type="submit" disabled={enviando}>
            {enviando ? 'Entrando…' : 'Entrar'}
          </button>
          <button type="button" className="link-botao login-link" onClick={() => trocarModo('esqueci')}>
            Esqueci minha senha
          </button>
        </form>
      ) : (
        <form className="cartao login-cartao" onSubmit={pedirLink} noValidate>
          <h1 className="login-marca">HealthSys</h1>
          <p className="login-subtitulo">
            Informe o e-mail da sua conta. Enviaremos um link para você criar uma nova senha.
          </p>

          {campoEmail}

          {erro && <p className="erro-geral" role="alert">{erro}</p>}
          {aviso && <p className="aviso-geral" role="status">{aviso}</p>}

          <button className="botao botao-largo" type="submit" disabled={enviando}>
            {enviando ? 'Enviando…' : 'Enviar link'}
          </button>
          <button type="button" className="link-botao login-link" onClick={() => trocarModo('entrar')}>
            Voltar para o login
          </button>
        </form>
      )}
    </div>
  );
}
