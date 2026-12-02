// Quem pode fazer o quê na tela, pensado como num hospital.
// A regra de verdade fica no servidor (SecurityConfig de cada microsserviço):
// a tela só esconde o que a pessoa não pode usar.

export const podeGerenciarUsuarios = (perfil) => perfil === 'ADMIN';

// A recepção abre e atualiza a ficha cadastral do paciente.
export const podeCadastrarPaciente = (perfil) => perfil === 'RECEPCIONISTA';

// Só um cadastro feito por engano pode ser excluído (o servidor recusa se já houver prontuário).
export const podeExcluirPaciente = (perfil) => perfil === 'ADMIN';

// Foto e documentos: quem atende o paciente. Laudo é dado clínico.
export const podeVerAnexos = (perfil) => ['RECEPCIONISTA', 'MEDICO', 'ENFERMEIRO'].includes(perfil);
export const podeEnviarLaudo = (perfil) => perfil === 'MEDICO' || perfil === 'ENFERMEIRO';

// LGPD: quem abriu os dados de cada paciente. Só o administrador consulta.
export const podeVerAcessos = (perfil) => perfil === 'ADMIN';

// Dado clínico é sigiloso: só médicos e enfermeiros veem o histórico.
export const podeVerClinico = (perfil) => perfil === 'MEDICO' || perfil === 'ENFERMEIRO';

// O médico registra consulta, retorno, urgência e emergência; o enfermeiro, o atendimento de enfermagem.
export const podeRegistrarAtendimento = (perfil) => perfil === 'MEDICO' || perfil === 'ENFERMEIRO';
export const tiposDeAtendimentoDoPerfil = (perfil) =>
  perfil === 'ENFERMEIRO' ? ['ENFERMAGEM'] : ['CONSULTA', 'RETORNO', 'URGENCIA', 'EMERGENCIA'];
export const podeRegistrarVacina = (perfil) => perfil === 'ENFERMEIRO';
export const podeRegistrarAlergia = (perfil) => perfil === 'MEDICO' || perfil === 'ENFERMEIRO';

// Prontuário (record-service)
export const podeRegistrarConsulta = (perfil) => perfil === 'MEDICO';
export const podeSolicitarExame = (perfil) => perfil === 'MEDICO';
export const podeRegistrarResultado = (perfil) => perfil === 'MEDICO' || perfil === 'ENFERMEIRO';
export const podePrescrever = (perfil) => perfil === 'MEDICO';

// Triagem (triage-service): a recepção abre, a enfermagem classifica, o médico atende e finaliza.
export const podeVerTriagens = (perfil) => ['RECEPCIONISTA', 'ENFERMEIRO', 'MEDICO'].includes(perfil);
export const podeAbrirTriagem = (perfil) => perfil === 'RECEPCIONISTA' || perfil === 'ENFERMEIRO';
export const podeAvaliarTriagem = (perfil) => perfil === 'ENFERMEIRO';
export const podeAtenderTriagem = (perfil) => perfil === 'MEDICO';
export const podeCancelarTriagem = (perfil) => podeVerTriagens(perfil);
// A recepção acompanha a fila, mas não vê sintomas nem sinais vitais.
export const podeVerDadosDaTriagem = (perfil) => perfil === 'ENFERMEIRO' || perfil === 'MEDICO';

// Agenda (triage-service): a recepção marca, cancela e faz o check-in; o médico vê as dele e conclui.
export const podeVerAgenda = (perfil) => perfil === 'RECEPCIONISTA' || perfil === 'MEDICO';
export const podeAgendar = (perfil) => perfil === 'RECEPCIONISTA';
export const podeConcluirConsulta = (perfil) => perfil === 'MEDICO';

// Escala de plantão: todos veem; o administrador escala; médico e enfermagem registram a própria presença.
export const podeEscalar = (perfil) => perfil === 'ADMIN';
export const temPlantao = (perfil) => perfil === 'MEDICO' || perfil === 'ENFERMEIRO';

// Relatórios: só números agregados. Plantões e presença da equipe é assunto do administrador.
export const podeVerRelatorios = (perfil) => perfil === 'ADMIN' || perfil === 'MEDICO';
export const podeVerRelatorioDePlantoes = (perfil) => perfil === 'ADMIN';

// Leitos (monitoring-service): todos veem a ocupação; o administrador cuida da estrutura (cadastrar/remover leitos),
// médico e enfermagem internam e dão alta, a enfermagem confirma a higienização.
export const podeVerLeitos = () => true;
export const podeGerenciarLeitos = (perfil) => perfil === 'ADMIN';
export const podeInternar = (perfil) => perfil === 'MEDICO' || perfil === 'ENFERMEIRO';
export const podeHigienizar = (perfil) => perfil === 'ENFERMEIRO';
// Sinais vitais ao vivo e alertas são dado clínico.
export const podeMonitorar = (perfil) => perfil === 'MEDICO' || perfil === 'ENFERMEIRO';
// O administrador não recebe avisos clínicos.
export const recebeNotificacoes = (perfil) => perfil !== 'ADMIN';


// Comunicação entre profissionais (RF17, RN42/RN43): só quem já tem acesso a dado clínico.
export const podeTrocarMensagens = (perfil) => perfil === 'MEDICO' || perfil === 'ENFERMEIRO';
