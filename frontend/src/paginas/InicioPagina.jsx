import { useEffect, useState } from 'react';
import { agendaApi, leitosApi, monitoramentoApi, pacientesApi, triagemApi, usuariosApi } from '../api.js';
import { ROTULO_PERFIL, hojeIso } from '../formatos.js';
import { podeGerenciarUsuarios, podeMonitorar, podeVerAgenda, podeVerTriagens, temPlantao } from '../permissoes.js';
import MeuPlantao from '../components/escala/MeuPlantao.jsx';

// O que cada perfil faz no sistema, como num hospital.
const PAPEIS = {
  ADMIN: [
    'Cadastra os usuários e os profissionais de saúde (CRM/COREN e especialidade).',
    'Cadastra os leitos do hospital e acompanha a ocupação.',
    'Cadastra as unidades da rede e monta a escala de plantão.',
    'Acompanha os relatórios, só com números agregados.',
    'Consulta os dados cadastrais dos pacientes.',
    'Não acessa dados clínicos (prontuário e triagem).',
  ],
  RECEPCIONISTA: [
    'Cadastra e atualiza os dados dos pacientes.',
    'Abre a triagem quando o paciente chega ao pronto-atendimento.',
    'Marca consultas, entrega o comprovante com QR e faz o check-in.',
    'Acompanha a fila e a ocupação dos leitos, sem ver os dados clínicos.',
  ],
  ENFERMEIRO: [
    'Avalia o paciente na triagem e classifica o risco.',
    'Registra atendimentos de enfermagem, vacinas aplicadas e alergias.',
    'Consulta o prontuário e registra resultados de exames.',
    'Interna pacientes nos leitos, acompanha os sinais vitais e confirma a higienização.',
    'Registra a entrada e a saída dos próprios plantões.',
    'Troca mensagens sobre os pacientes com médicos e outros enfermeiros.',
  ],
  MEDICO: [
    'Chama o paciente da fila, atende e finaliza a triagem.',
    'Acompanha a própria agenda, é avisado quando o paciente chega e conclui a consulta.',
    'Registra consultas e atendimentos, solicita exames e prescreve medicamentos.',
    'Registra alergias e consulta todo o histórico clínico.',
    'Acompanha os monitores dos leitos e é avisado quando um paciente piora.',
    'Registra a presença nos próprios plantões e consulta os relatórios.',
    'Troca mensagens sobre os pacientes com a equipe de enfermagem e outros médicos.',
  ],
};

/** RF19 (início): resumo do dia de acordo com o perfil, com atalhos para as seções. */
export default function InicioPagina({ usuarioLogado, irPara }) {
  const perfil = usuarioLogado.perfil;
  const [dados, setDados] = useState({ carregando: true });

  useEffect(() => {
    let ativo = true;
    Promise.allSettled([
      pacientesApi.listar('', { tamanho: 1 }), // só o total interessa aqui
      podeVerTriagens(perfil) ? triagemApi.listar() : Promise.resolve(null),
      podeGerenciarUsuarios(perfil) ? usuariosApi.listar() : Promise.resolve(null),
      leitosApi.ocupacao(),
      podeMonitorar(perfil) ? monitoramentoApi.alertas(true) : Promise.resolve(null),
      podeVerAgenda(perfil)
        ? agendaApi.consultas({ inicio: `${hojeIso()}T00:00:00`, fim: `${hojeIso()}T23:59:59` })
        : Promise.resolve(null),
    ]).then((resultados) => {
      if (!ativo) return;
      const [pacientes, triagens, usuarios, ocupacao, alertas, consultas] = resultados.map(
        (r) => (r.status === 'fulfilled' ? r.value : null));
      setDados({
        carregando: false,
        pacientes, triagens, usuarios, ocupacao, alertas, consultas,
        falhou: resultados.some((r) => r.status === 'rejected'),
      });
    });
    return () => { ativo = false; };
  }, [perfil]);

  const cartoes = montarCartoes(perfil, dados);

  return (
    <main className="inicio">
      <section className="cartao inicio-boas-vindas">
        <h2>Olá, {usuarioLogado.nome.split(' ')[0]}</h2>
        <p className="linha-secundaria">Você entrou como {ROTULO_PERFIL[perfil] ?? perfil}. No HealthSys, o seu perfil:</p>
        <ul className="lista-papel">
          {(PAPEIS[perfil] ?? []).map((p) => <li key={p}>{p}</li>)}
        </ul>
      </section>

      {temPlantao(perfil) && <MeuPlantao usuarioLogado={usuarioLogado} />}

      {dados.falhou && (
        <p className="nota">Alguns números não puderam ser carregados agora: um dos serviços não respondeu.</p>
      )}

      <section className="painel">
        {cartoes.map((c) => (
          <button key={c.titulo} className={`cartao painel-cartao ${c.destaque ? `painel-${c.destaque}` : ''}`}
                  onClick={() => c.ir && irPara(c.ir)} disabled={!c.ir}>
            <span className="painel-numero">{dados.carregando ? '…' : (c.valor ?? '—')}</span>
            <span className="painel-titulo">{c.titulo}</span>
            {c.detalhe && <span className="linha-secundaria">{c.detalhe}</span>}
          </button>
        ))}
      </section>
    </main>
  );
}

function contar(lista, filtro) {
  return lista ? lista.filter(filtro).length : null;
}

function montarCartoes(perfil, dados) {
  const lista = montarCartoesDoPerfil(perfil, dados);
  const { ocupacao, alertas, consultas } = dados;
  if (consultas) {
    const validas = consultas.filter((c) => c.status !== 'CANCELADO');
    const presentes = validas.filter((c) => c.status === 'PRESENTE').length;
    lista.push({ titulo: 'Consultas de hoje', valor: validas.length, ir: 'agenda',
      detalhe: presentes ? `${presentes} paciente(s) aguardando` : 'Agenda do dia',
      destaque: perfil === 'MEDICO' && presentes ? 'alerta' : null });
  }
  if (ocupacao) {
    const ocupados = ocupacao.reduce((t, o) => t + o.ocupados, 0);
    const total = ocupacao.reduce((t, o) => t + o.total, 0);
    const uti = ocupacao.find((o) => o.setor === 'UTI');
    lista.push({ titulo: 'Leitos ocupados', valor: `${ocupados}/${total}`, ir: 'leitos',
      detalhe: uti ? `UTI com ${uti.taxaOcupacao}% de ocupação` : null,
      destaque: uti && uti.taxaOcupacao >= 90 ? 'alerta' : null });
  }
  if (alertas) {
    const criticos = alertas.filter((a) => a.gravidade === 'CRITICO').length;
    lista.push({ titulo: 'Alertas dos monitores', valor: alertas.length, ir: 'leitos',
      detalhe: criticos ? `${criticos} crítico(s) sem reconhecimento` : 'Sinais vitais dos leitos',
      destaque: alertas.length ? 'alerta' : null });
  }
  return lista;
}

function montarCartoesDoPerfil(perfil, { pacientes, triagens, usuarios }) {
  const totalPacientes = { titulo: 'Pacientes cadastrados', valor: pacientes?.totalElementos, ir: 'pacientes' };
  const semAvaliacao = contar(triagens, (t) => t.status === 'PENDENTE' && !t.classificacaoRisco);
  const aguardandoMedico = contar(triagens, (t) => t.status === 'PENDENTE' && t.classificacaoRisco);
  const graves = contar(triagens, (t) => t.status === 'PENDENTE' && ['CRITICO', 'ALTO'].includes(t.classificacaoRisco));
  const emAtendimento = contar(triagens, (t) => t.status === 'EM_ATENDIMENTO');
  const naFila = contar(triagens, (t) => t.status === 'PENDENTE');

  if (perfil === 'ADMIN') {
    const porPerfil = (p) => contar(usuarios, (u) => u.perfil === p);
    return [
      { titulo: 'Usuários do sistema', valor: usuarios?.length, ir: 'usuarios',
        detalhe: usuarios ? `${porPerfil('MEDICO')} médicos · ${porPerfil('ENFERMEIRO')} enfermeiros · ${porPerfil('RECEPCIONISTA')} recepção` : null },
      totalPacientes,
    ];
  }
  if (perfil === 'RECEPCIONISTA') {
    return [
      totalPacientes,
      { titulo: 'Na fila da triagem', valor: naFila, ir: 'triagem' },
      { titulo: 'Em atendimento', valor: emAtendimento, ir: 'triagem' },
    ];
  }
  if (perfil === 'ENFERMEIRO') {
    return [
      { titulo: 'Aguardando avaliação', valor: semAvaliacao, ir: 'triagem', destaque: semAvaliacao ? 'alerta' : null,
        detalhe: 'Pacientes sem classificação de risco' },
      { titulo: 'Aguardando o médico', valor: aguardandoMedico, ir: 'triagem' },
      totalPacientes,
    ];
  }
  // MEDICO
  return [
    { titulo: 'Aguardando atendimento', valor: aguardandoMedico, ir: 'triagem',
      detalhe: graves ? `${graves} com risco alto ou crítico` : 'Já classificados pela enfermagem',
      destaque: graves ? 'alerta' : null },
    { titulo: 'Em atendimento', valor: emAtendimento, ir: 'triagem' },
    totalPacientes,
  ];
}
