import { CONSELHO, ROTULO_PERFIL, formatarDataHora } from '../formatos.js';

export default function UsuarioLista({ usuarios, carregando, idLogado, onEditar, onExcluir, onReenviar, onDefinirAtivo }) {
  if (carregando && usuarios.length === 0) return <p className="vazio">Carregando…</p>;
  if (usuarios.length === 0) return <p className="vazio">Nenhum usuário encontrado.</p>;

  return (
    <div className="tabela-rolagem">
      <table className="tabela tabela-usuarios">
        <thead>
          <tr>
            <th>Usuário</th>
            <th>Perfil e unidade</th>
            <th>Registro</th>
            <th aria-label="Ações"></th>
          </tr>
        </thead>
        <tbody>
          {usuarios.map((u) => (
            <tr key={u.id} className={u.ativo ? undefined : 'registro-apagado'}>
              <td title={`Usuário nº ${u.id}, criado em ${formatarDataHora(u.criadoEm)}`}>
                <div>{u.nome}{u.id === idLogado && <span className="secundario"> (você)</span>}</div>
                <div className="linha-secundaria">
                  {u.email}
                  {!u.ativo && <span className="etiqueta etiqueta-inativo">Inativo</span>}
                  {!u.emailVerificado && <span className="etiqueta etiqueta-pendente">Confirmação pendente</span>}
                </div>
              </td>
              <td>
                <span className={`etiqueta etiqueta-${u.perfil.toLowerCase()}`}>{ROTULO_PERFIL[u.perfil] ?? u.perfil}</span>
                {u.unidadeNome && <div className="linha-secundaria">{u.unidadeNome}</div>}
              </td>
              <td>
                {u.registroProfissional ? (
                  <>
                    <div>{CONSELHO[u.perfil]}-{u.ufRegistro} {u.registroProfissional}</div>
                    {u.especialidade && <div className="linha-secundaria">{u.especialidade}</div>}
                  </>
                ) : (
                  // Conta de médico/enfermeiro criada antes do registro existir: pede para completar.
                  <span className="secundario">{CONSELHO[u.perfil] ? 'Não informado' : '—'}</span>
                )}
              </td>
              <td>
                <div className="acoes-linha acoes-quebra">
                  {!u.emailVerificado && (
                    <button className="botao botao-leve" onClick={() => onReenviar(u)}
                            title="Envia de novo o link de confirmação de e-mail">Reenviar link</button>
                  )}
                  <button className="botao botao-leve" onClick={() => onEditar(u)}>Editar</button>
                  {/* O próprio usuário logado não pode se desativar nem se excluir (regra também validada no backend). */}
                  {u.id !== idLogado && (
                    <>
                      <button className="botao botao-leve" onClick={() => onDefinirAtivo(u, !u.ativo)}>
                        {u.ativo ? 'Desativar' : 'Reativar'}
                      </button>
                      <button className="botao botao-perigo" onClick={() => onExcluir(u)}>Excluir</button>
                    </>
                  )}
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
