import { QRCodeSVG } from 'qrcode.react';
import { formatarDataHora, formatarHora } from '../../formatos.js';

/** Comprovante de agendamento com o QR do código de check-in. "Imprimir" também permite salvar em PDF. */
export default function Comprovante({ consulta, onFechar }) {
  const codigo = consulta.codigoCheckin;
  return (
    <>
      <div className="comprovante">
        <h3>HealthSys — Comprovante de agendamento</h3>
        <dl className="dados">
          <Linha rotulo="Paciente" valor={consulta.pacienteNome} />
          <Linha rotulo="Médico" valor={consulta.medicoNome} />
          {consulta.especialidade && <Linha rotulo="Especialidade" valor={consulta.especialidade} />}
          <Linha rotulo="Sala" valor={consulta.sala} />
          <Linha rotulo="Quando" valor={`${formatarDataHora(consulta.inicio)} às ${formatarHora(consulta.fim)}`} />
        </dl>
        <div className="comprovante-qr">
          {/* Fundo branco e margem também no tema escuro: sem isso o leitor não reconhece o QR. */}
          <QRCodeSVG value={codigo} size={180} marginSize={3} bgColor="#ffffff" fgColor="#000000"
                     title={`QR do código ${codigo}`} />
          <strong className="codigo-checkin">{codigo}</strong>
        </div>
        <p className="linha-secundaria">
          Apresente este código na recepção. O check-in vai de 60 minutos antes até 15 minutos depois do horário.
        </p>
      </div>
      <div className="acoes nao-imprimir">
        <button className="botao" type="button" onClick={() => window.print()}>Imprimir / salvar PDF</button>
        <button className="botao botao-leve" type="button" onClick={onFechar}>Fechar</button>
      </div>
    </>
  );
}

function Linha({ rotulo, valor }) {
  return (
    <div className="dados-linha">
      <dt>{rotulo}</dt>
      <dd>{valor}</dd>
    </div>
  );
}
