import { useRef, useState } from 'react';
import { agendaApi } from '../../api.js';
import { formatarHora } from '../../formatos.js';

/**
 * Chamada da recepção: digitar o código do comprovante ou lê-lo com um leitor de QR
 * (o leitor USB "digita" o código e manda Enter). O campo volta a ficar pronto para o próximo.
 */
export default function CheckinForm({ onRegistrado }) {
  const [codigo, setCodigo] = useState('');
  const [resultado, setResultado] = useState(null); // { ok, texto }
  const [enviando, setEnviando] = useState(false);
  const campo = useRef(null);

  async function enviar(e) {
    e.preventDefault();
    if (!codigo.trim() || enviando) return;
    setEnviando(true);
    setResultado(null);
    try {
      const c = await agendaApi.checkin(codigo.trim());
      setResultado({
        ok: true,
        texto: `${c.pacienteNome} chegou para ${formatarHora(c.inicio)} com ${c.medicoNome}, sala ${c.sala}.`,
      });
      onRegistrado();
    } catch (err) {
      setResultado({ ok: false, texto: err.message });
    } finally {
      setCodigo('');
      setEnviando(false);
      campo.current?.focus();
    }
  }

  return (
    <section className="cartao">
      <h2>Check-in</h2>
      <form className="checkin" onSubmit={enviar}>
        <input ref={campo} className="busca" value={codigo} onChange={(e) => setCodigo(e.target.value.toUpperCase())}
               placeholder="Código do comprovante (digite ou leia o QR)" aria-label="Código do comprovante"
               autoComplete="off" spellCheck={false} maxLength={20} />
        <button className="botao" type="submit" disabled={enviando}>{enviando ? 'Conferindo…' : 'Fazer check-in'}</button>
      </form>
      {resultado && (
        <p className={resultado.ok ? 'aviso-geral' : 'erro-geral'} role={resultado.ok ? 'status' : 'alert'}>
          {resultado.texto}
        </p>
      )}
    </section>
  );
}
