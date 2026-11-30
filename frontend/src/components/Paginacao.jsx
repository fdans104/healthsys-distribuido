/** "Anterior | Página 2 de 500 | Próxima". A API conta as páginas a partir de 0. */
export default function Paginacao({ pagina, totalPaginas, total, carregando, onMudar }) {
  if (total === 0) return null;
  return (
    <nav className="paginacao" aria-label="Páginas da lista de pacientes">
      <span className="linha-secundaria num">
        {total.toLocaleString('pt-BR')} {total === 1 ? 'paciente' : 'pacientes'}
      </span>
      <div className="paginacao-controles">
        <button className="botao botao-leve" disabled={carregando || pagina === 0}
                onClick={() => onMudar(pagina - 1)}>
          ← Anterior
        </button>
        <span className="num" aria-live="polite">Página {pagina + 1} de {Math.max(totalPaginas, 1)}</span>
        <button className="botao botao-leve" disabled={carregando || pagina + 1 >= totalPaginas}
                onClick={() => onMudar(pagina + 1)}>
          Próxima →
        </button>
      </div>
    </nav>
  );
}
