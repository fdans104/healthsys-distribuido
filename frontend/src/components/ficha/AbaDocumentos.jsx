import { useEffect, useRef, useState } from 'react';
import { anexosApi } from '../../api.js';
import { podeEnviarLaudo } from '../../permissoes.js';
import { ROTULO_CATEGORIA_ANEXO, formatarDataHora, formatarTamanho } from '../../formatos.js';
import { ACEITA_DOCUMENTO, ACEITA_IMAGEM, validarArquivo } from '../../arquivos.js';
import Campo from '../Campo.jsx';
import { ListaRegistros } from './Registros.jsx';

/** Foto e anexos do paciente: documentos, laudos (só médico e enfermeiro) e termo de consentimento. */
export default function AbaDocumentos({ pacienteId, perfil, mostrarAviso, setErro, onFotoEnviada }) {
  const [itens, setItens] = useState([]);
  const [carregando, setCarregando] = useState(true);
  const [categoria, setCategoria] = useState('DOCUMENTO');
  const [arquivo, setArquivo] = useState(null);
  const [errosCampo, setErrosCampo] = useState({});
  const [enviando, setEnviando] = useState(false);
  const campoArquivo = useRef(null);

  const categorias = Object.keys(ROTULO_CATEGORIA_ANEXO).filter((c) => c !== 'LAUDO' || podeEnviarLaudo(perfil));
  const somenteImagem = categoria === 'FOTO';

  async function carregar() {
    setCarregando(true);
    try {
      setItens(await anexosApi.listar(pacienteId));
    } catch (e) {
      setErro(e.message);
    } finally {
      setCarregando(false);
    }
  }

  useEffect(() => {
    carregar();
  }, [pacienteId]);

  async function enviar(e) {
    e.preventDefault();
    setErro('');
    const problema = validarArquivo(arquivo, { somenteImagem });
    if (problema) {
      setErrosCampo({ arquivo: problema });
      return;
    }
    setEnviando(true);
    setErrosCampo({});
    try {
      const anexo = await anexosApi.enviar(pacienteId, categoria, arquivo);
      setArquivo(null);
      if (campoArquivo.current) campoArquivo.current.value = '';
      mostrarAviso(`${anexo.nomeOriginal} foi anexado.`);
      if (anexo.categoria === 'FOTO') onFotoEnviada();
      await carregar();
    } catch (err) {
      setErrosCampo(err.campos || {});
      setErro(err.message);
    } finally {
      setEnviando(false);
    }
  }

  async function baixar(anexo) {
    setErro('');
    try {
      await anexosApi.baixar(pacienteId, anexo);
    } catch (e) {
      setErro(e.message);
    }
  }

  return (
    <>
      <h3 className="titulo-aba">Documentos</h3>

      <form className="form-ficha" onSubmit={enviar} noValidate>
        <Campo rotulo="Categoria" erro={errosCampo.categoria}>
          <select value={categoria} onChange={(e) => { setCategoria(e.target.value); setErrosCampo({}); }}>
            {categorias.map((c) => <option key={c} value={c}>{ROTULO_CATEGORIA_ANEXO[c]}</option>)}
          </select>
        </Campo>
        <Campo rotulo={somenteImagem ? 'Imagem PNG ou JPEG (até 5 MB)' : 'PDF, PNG ou JPEG (até 5 MB)'}
               erro={errosCampo.arquivo}>
          <input
            ref={campoArquivo}
            type="file"
            accept={somenteImagem ? ACEITA_IMAGEM : ACEITA_DOCUMENTO}
            onChange={(e) => { setArquivo(e.target.files[0] ?? null); setErrosCampo({}); }}
          />
        </Campo>
        <button className="botao" type="submit" disabled={enviando}>
          {enviando ? 'Enviando…' : 'Anexar'}
        </button>
      </form>

      <ListaRegistros itens={itens} carregando={carregando} vazio="Nenhum arquivo anexado.">
        {itens.map((a) => (
          <li key={a.id} className="registro">
            <div className="registro-topo">
              <p className="registro-titulo anexo-nome">{a.nomeOriginal}</p>
              <button className="botao botao-leve" onClick={() => baixar(a)}>Baixar</button>
            </div>
            <p className="registro-texto">
              {ROTULO_CATEGORIA_ANEXO[a.categoria] ?? a.categoria} · {formatarTamanho(a.tamanhoBytes)}
            </p>
            <p className="linha-secundaria">
              Enviado por {a.enviadoPorNome ?? 'usuário não identificado'} em {formatarDataHora(a.enviadoEm)}
            </p>
          </li>
        ))}
      </ListaRegistros>
    </>
  );
}
