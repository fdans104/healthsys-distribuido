// Formatação de valores para exibição e máscaras de digitação.

export const ROTULO_PERFIL = {
  ADMIN: 'Administrador',
  RECEPCIONISTA: 'Recepcionista',
  MEDICO: 'Médico',
  ENFERMEIRO: 'Enfermeiro',
};
// Conselho de cada profissional de saúde (os outros perfis não têm registro).
export const CONSELHO = { MEDICO: 'CRM', ENFERMEIRO: 'COREN' };
export const UFS = ['AC', 'AL', 'AM', 'AP', 'BA', 'CE', 'DF', 'ES', 'GO', 'MA', 'MG', 'MS', 'MT', 'PA', 'PB', 'PE',
  'PI', 'PR', 'RJ', 'RN', 'RO', 'RR', 'RS', 'SC', 'SE', 'SP', 'TO'];
export const ESPECIALIDADES = ['Cardiologia', 'Clínica Geral', 'Dermatologia', 'Emergência', 'Ginecologia',
  'Neurologia', 'Ortopedia', 'Pediatria', 'Psiquiatria'];
export const ROTULO_RISCO = { CRITICO: 'Crítico', ALTO: 'Alto', MEDIO: 'Médio', BAIXO: 'Baixo' };
// Classificação de risco (RN38), do mais grave para o mais leve, com o que cada nível significa na fila.
export const RISCOS = [
  { valor: 'CRITICO', rotulo: 'Crítico', descricao: 'Emergência: atendimento imediato' },
  { valor: 'ALTO', rotulo: 'Alto', descricao: 'Muito urgente' },
  { valor: 'MEDIO', rotulo: 'Médio', descricao: 'Urgente' },
  { valor: 'BAIXO', rotulo: 'Baixo', descricao: 'Pouco urgente' },
];
export const ROTULO_STATUS_TRIAGEM = {
  PENDENTE: 'Aguardando',
  EM_ATENDIMENTO: 'Em atendimento',
  FINALIZADA: 'Finalizada',
  CANCELADA: 'Cancelada',
};
export const ROTULO_STATUS_CONSULTA = {
  AGENDADO: 'Agendada',
  PRESENTE: 'Paciente presente',
  CONCLUIDO: 'Concluída',
  FALTOU: 'Faltou',
  CANCELADO: 'Cancelada',
};
// Sugestões no formulário; a sala é texto livre.
export const SALAS = ['CONS-01', 'CONS-02', 'CONS-03', 'CONS-04', 'CONS-05'];
export const ROTULO_TIPO_EXAME = { LABORATORIAL: 'Laboratorial', IMAGEM: 'Imagem', OUTRO: 'Outro' };
export const ROTULO_VIA = {
  ORAL: 'Oral',
  INTRAVENOSA: 'Intravenosa',
  INTRAMUSCULAR: 'Intramuscular',
  SUBCUTANEA: 'Subcutânea',
  TOPICA: 'Tópica',
  INALATORIA: 'Inalatória',
  OUTRA: 'Outra',
};
export const ROTULO_TIPO_ATENDIMENTO = {
  CONSULTA: 'Consulta',
  RETORNO: 'Retorno',
  URGENCIA: 'Urgência',
  EMERGENCIA: 'Emergência',
  ENFERMAGEM: 'Atendimento de enfermagem',
};
export const ROTULO_SEXO = { M: 'Masculino', F: 'Feminino', O: 'Outro' };
export const ROTULO_CATEGORIA_ANEXO = {
  DOCUMENTO: 'Documento',
  LAUDO: 'Laudo',
  TERMO_CONSENTIMENTO: 'Termo de consentimento',
  FOTO: 'Foto do paciente',
};
export const ROTULO_SETOR = { UTI: 'UTI', ENFERMARIA: 'Enfermaria', EMERGENCIA: 'Emergência' };
export const SETORES = ['UTI', 'ENFERMARIA', 'EMERGENCIA'];
export const ROTULO_STATUS_LEITO = { LIVRE: 'Livre', OCUPADO: 'Ocupado', HIGIENIZACAO: 'Em higienização' };
export const ROTULO_SETOR_PLANTAO = { ...ROTULO_SETOR, AMBULATORIO: 'Ambulatório' };
export const ROTULO_STATUS_PLANTAO = {
  PREVISTO: 'Previsto',
  PRESENTE: 'Em plantão',
  CONCLUIDO: 'Concluído',
  AUSENTE: 'Sem entrada',
};
export const ROTULO_TIPO_UNIDADE = { HOSPITAL: 'Hospital', UPA: 'UPA', UBS: 'UBS' };
export const ROTULO_GRAVIDADE = { CRITICO: 'Crítico', ATENCAO: 'Atenção', INFO: 'Informação' };

const digitos = (v) => (v ?? '').replace(/\D/g, '');

/** 52998224725 -> 529.982.247-25 (também serve de máscara enquanto digita). */
export function formatarCpf(valor) {
  const d = digitos(valor).slice(0, 11);
  return d
    .replace(/^(\d{3})(\d)/, '$1.$2')
    .replace(/^(\d{3})\.(\d{3})(\d)/, '$1.$2.$3')
    .replace(/\.(\d{3})(\d{1,2})$/, '.$1-$2');
}

/** 85988880001 -> (85) 98888-0001 ; 8532120000 -> (85) 3212-0000 */
export function formatarTelefone(valor) {
  const d = digitos(valor).slice(0, 11);
  if (d.length <= 2) return d.length ? `(${d}` : '';
  const ddd = d.slice(0, 2);
  const resto = d.slice(2);
  const corte = d.length === 11 ? 5 : 4;
  return resto.length > corte
    ? `(${ddd}) ${resto.slice(0, corte)}-${resto.slice(corte)}`
    : `(${ddd}) ${resto}`;
}

/** 1536 -> "2 KB" ; 2621440 -> "2,5 MB" */
export function formatarTamanho(bytes) {
  if (bytes < 1024 * 1024) return `${Math.max(1, Math.round(bytes / 1024))} KB`;
  return `${(bytes / (1024 * 1024)).toLocaleString('pt-BR', { maximumFractionDigits: 1 })} MB`;
}

/** "1990-05-15" -> "15/05/1990" (sem converter fuso, que poderia mudar o dia). */
export function formatarData(iso) {
  if (!iso) return '—';
  const [ano, mes, dia] = iso.slice(0, 10).split('-');
  return `${dia}/${mes}/${ano}`;
}

export function formatarDataHora(iso) {
  if (!iso) return '—';
  return new Date(iso).toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' });
}

export function hojeIso() {
  return dataHoraLocal(new Date()).slice(0, 10);
}

/** Date -> "2026-11-16T15:30" no horário do computador (formato do campo datetime-local). */
export function dataHoraLocal(d) {
  const p = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`;
}

/** "2026-11-16T15:30:00" -> "15:30" */
export function formatarHora(iso) {
  return iso ? new Date(iso).toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' }) : '—';
}

/** Data e hora de agora no formato do campo datetime-local ("2026-11-16T15:30"). */
export function agoraIsoLocal() {
  return dataHoraLocal(new Date());
}

/** "há 25 min", "há 2 h": quanto tempo passou desde uma data (usado na fila da triagem). */
export function tempoDesde(iso) {
  if (!iso) return '';
  const minutos = Math.max(0, Math.round((Date.now() - new Date(iso).getTime()) / 60000));
  if (minutos < 1) return 'agora';
  if (minutos < 60) return `há ${minutos} min`;
  const horas = Math.floor(minutos / 60);
  if (horas < 24) return `há ${horas} h${minutos % 60 ? ` ${minutos % 60} min` : ''}`;
  return `há ${Math.floor(horas / 24)} dia(s)`;
}
