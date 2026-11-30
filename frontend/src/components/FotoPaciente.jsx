import { useEffect, useState } from 'react';
import { anexosApi } from '../api.js';

/** Foto do paciente na ficha. Sem foto (ou se o serviço não responder), mostra as iniciais. */
export default function FotoPaciente({ pacienteId, nome, versao }) {
  const [endereco, setEndereco] = useState(null);

  useEffect(() => {
    let ativo = true;
    let criado = null;
    setEndereco(null);
    anexosApi.foto(pacienteId)
      .then((arquivo) => {
        if (!ativo) return;
        criado = URL.createObjectURL(arquivo);
        setEndereco(criado);
      })
      .catch(() => {}); // 404 = paciente sem foto
    return () => {
      ativo = false;
      if (criado) URL.revokeObjectURL(criado);
    };
  }, [pacienteId, versao]);

  if (endereco) {
    return <img className="foto-paciente" src={endereco} alt={`Foto de ${nome}`} />;
  }
  const partes = nome.trim().split(/\s+/);
  const iniciais = (partes[0][0] + (partes.length > 1 ? partes[partes.length - 1][0] : '')).toUpperCase();
  return <div className="foto-paciente foto-vazia" aria-hidden="true">{iniciais}</div>;
}
