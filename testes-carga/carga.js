// Teste de carga do HealthSys (RNF22) com k6.
// Simula profissionais usando o sistema ao mesmo tempo: buscar pacientes, abrir a ficha, ver a fila e os leitos.
// Meta (ficha de avaliação, "Desempenho"): 95% das respostas em menos de 2 s e menos de 1% de erros.
//
// Como rodar (com o sistema no ar):
//   docker compose --profile carga run --rm k6                        -> cenário "carga" (padrão)
//   docker compose --profile carga run --rm -e CENARIO=fumaca k6      -> 1 usuário, confere se está tudo ok
//   docker compose --profile carga run --rm -e CENARIO=estresse k6    -> sobe até 300 usuários para achar o limite
// Dica: gere 10.000 pacientes antes (docker compose run --rm --build seed-pacientes) e acompanhe no Grafana.
import http from 'k6/http';
import { check, group, sleep } from 'k6';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const CENARIO = __ENV.CENARIO || 'carga';

const CENARIOS = {
  fumaca: { executor: 'constant-vus', vus: 1, duration: '30s' },
  carga: {
    executor: 'ramping-vus',
    startVUs: 0,
    stages: [
      { duration: '30s', target: 50 }, // sobe até 50 usuários
      { duration: '2m', target: 50 },  // mantém
      { duration: '30s', target: 0 },  // desce
    ],
  },
  estresse: {
    executor: 'ramping-vus',
    startVUs: 0,
    stages: [
      { duration: '1m', target: 100 },
      { duration: '1m', target: 200 },
      { duration: '1m', target: 300 }, // a partir daqui procuramos a sobrecarga
      { duration: '1m', target: 300 },
      { duration: '30s', target: 0 },
    ],
  },
};

export const options = {
  scenarios: { [CENARIO]: CENARIOS[CENARIO] || CENARIOS.carga },
  thresholds: {
    http_req_duration: ['p(95)<2000'], // RNF de desempenho: respostas em menos de 2 s
    http_req_failed: ['rate<0.01'],    // menos de 1% de erros
    'http_req_duration{operacao:buscar_pacientes}': ['p(95)<2000'],
    'http_req_duration{operacao:ficha_paciente}': ['p(95)<2000'],
  },
  summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
};

const NOMES = ['maria', 'jose', 'ana', 'joao', 'silva', 'souza', 'oliveira', 'santos', 'lima', 'costa'];

/** Faz login uma vez (o BCrypt é lento de propósito) e reaproveita o token em todos os usuários virtuais. */
export function setup() {
  const resposta = http.post(`${BASE}/api/v1/auth/login`,
    JSON.stringify({ email: __ENV.ADMIN_EMAIL || 'admin@healthsys.com', senha: __ENV.ADMIN_SENHA || 'admin123' }),
    { headers: { 'Content-Type': 'application/json' } });
  if (resposta.status !== 200) {
    throw new Error(`Login falhou (${resposta.status}). O sistema está no ar? ${resposta.body}`);
  }
  return { token: resposta.json('token') };
}

export default function (dados) {
  const params = (operacao) => ({ headers: { Authorization: `Bearer ${dados.token}` }, tags: { operacao } });

  group('buscar pacientes', () => {
    const termo = NOMES[Math.floor(Math.random() * NOMES.length)];
    const r = http.get(`${BASE}/api/v1/pacientes?busca=${termo}&page=0&size=20&sort=nome,asc`, params('buscar_pacientes'));
    check(r, { 'busca 200': (x) => x.status === 200 });
    const lista = r.status === 200 ? r.json('conteudo') : [];
    if (lista && lista.length > 0) {
      const id = lista[Math.floor(Math.random() * lista.length)].id;
      // A ficha vem do cache Redis a partir da segunda leitura (RNF10).
      const ficha = http.get(`${BASE}/api/v1/pacientes/${id}`, params('ficha_paciente'));
      check(ficha, { 'ficha 200': (x) => x.status === 200 });
    }
  });

  group('painel', () => {
    const ocupacao = http.get(`${BASE}/api/v1/leitos/ocupacao`, params('ocupacao_leitos'));
    check(ocupacao, { 'ocupação 200': (x) => x.status === 200 });
    const pagina = http.get(`${BASE}/api/v1/pacientes?page=0&size=1`, params('total_pacientes'));
    check(pagina, { 'total 200': (x) => x.status === 200 });
  });

  sleep(1 + Math.random()); // tempo de "leitura" do usuário entre uma ação e outra
}

/** Registra os resultados (RNF22): um resumo em texto e o JSON completo em testes-carga/resultados/. */
export function handleSummary(resumo) {
  const agora = new Date().toISOString().replace(/[:.]/g, '-');
  const m = resumo.metrics;
  const ms = (v) => (v === undefined ? '-' : `${v.toFixed(0)} ms`);
  const duracao = m.http_req_duration ? m.http_req_duration.values : {};
  const falhas = m.http_req_failed ? m.http_req_failed.values.rate * 100 : 0;
  const reqs = m.http_reqs ? m.http_reqs.values : { count: 0, rate: 0 };
  const vus = m.vus_max ? m.vus_max.values.max : '-';
  const aprovados = Object.entries(m)
    .filter(([, metrica]) => metrica.thresholds)
    .map(([nome, metrica]) => Object.entries(metrica.thresholds)
      .map(([regra, r]) => `  ${r.ok ? 'OK   ' : 'FALHOU'} ${nome} ${regra}`).join('\n'))
    .join('\n');

  const texto = [
    `HealthSys - teste de carga - cenário "${CENARIO}" - ${new Date().toISOString()}`,
    `Alvo: ${BASE}`,
    `Usuários simultâneos (máximo): ${vus}`,
    `Requisições: ${reqs.count} (${reqs.rate.toFixed(1)} por segundo)`,
    `Tempo de resposta: média ${ms(duracao.avg)}, mediana ${ms(duracao.med)}, p95 ${ms(duracao['p(95)'])}, p99 ${ms(duracao['p(99)'])}, máximo ${ms(duracao.max)}`,
    `Erros: ${falhas.toFixed(2)}%`,
    'Metas:',
    aprovados,
    '',
  ].join('\n');

  return {
    stdout: texto,
    [`/scripts/resultados/${CENARIO}-${agora}.txt`]: texto,
    [`/scripts/resultados/${CENARIO}-${agora}.json`]: JSON.stringify(resumo, null, 2),
  };
}
