import { useEffect, useMemo, useState } from 'react';
import { relatoriosApi } from '../api.js';
import { baixarCsv } from '../csv.js';
import {
  ROTULO_PERFIL, ROTULO_RISCO, ROTULO_SETOR, dataHoraLocal, formatarData,
} from '../formatos.js';
import { podeVerRelatorioDePlantoes } from '../permissoes.js';
import Quadro from '../components/relatorios/Quadro.jsx';
import { Barras, Indicadores, Linha, Rosca, SERIES, Tabela, numero } from '../components/relatorios/Pecas.jsx';

const PERIODOS = [
  { id: 'hoje', rotulo: 'Hoje', dias: 1 },
  { id: '7', rotulo: '7 dias', dias: 7 },
  { id: '30', rotulo: '30 dias', dias: 30 },
];

const CORES_RISCO = ['#c92a2a', '#e8590c', '#f59f00', '#2b8a3e', '#868e96'];
const rotuloRisco = (r) => ROTULO_RISCO[r] ?? 'Sem classificação';
const diaCurto = (iso) => formatarData(iso).slice(0, 5);
const mesCurto = (mes) => `${mes.slice(5)}/${mes.slice(2, 4)}`;

function intervalo(dias) {
  const fim = new Date();
  const inicio = new Date();
  inicio.setDate(inicio.getDate() - (dias - 1));
  return { inicio: dataHoraLocal(inicio).slice(0, 10), fim: dataHoraLocal(fim).slice(0, 10) };
}

/**
 * Relatórios gerais: um quadro por serviço, todos com o mesmo período.
 * Só números agregados e nomes de profissionais, nunca de pacientes (LGPD).
 */
export default function RelatoriosPagina({ usuarioLogado }) {
  const [periodoId, setPeriodoId] = useState('30');
  const [versao, setVersao] = useState(0); // muda no "Atualizar"
  const [imprimindo, setImprimindo] = useState(null);
  const periodo = useMemo(() => intervalo(PERIODOS.find((p) => p.id === periodoId).dias), [periodoId, versao]);

  // Imprime depois que a tela já escondeu os outros quadros.
  useEffect(() => {
    if (!imprimindo) return undefined;
    const terminar = () => setImprimindo(null);
    window.addEventListener('afterprint', terminar);
    const t = setTimeout(() => window.print(), 100);
    return () => {
      clearTimeout(t);
      window.removeEventListener('afterprint', terminar);
    };
  }, [imprimindo]);

  const comum = { periodo, imprimindo, onImprimir: setImprimindo };
  const arquivo = (nome) => `${nome}_${periodo.inicio}_a_${periodo.fim}.csv`;

  return (
    <main className={`conteudo conteudo-unico relatorios ${imprimindo && imprimindo !== 'tudo' ? 'imprimindo-um' : ''}`}>
      <section className="cartao relatorios-topo">
        <div className="cartao-topo">
          <h2>Relatórios {usuarioLogado.unidadeNome ? `— ${usuarioLogado.unidadeNome}` : ''}</h2>
          <div className="acoes nao-imprimir">
            <button className="botao botao-leve" onClick={() => setVersao((v) => v + 1)}>Atualizar</button>
            <button className="botao botao-leve" onClick={() => setImprimindo('tudo')}>Imprimir tudo</button>
          </div>
        </div>
        <div className="filtros nao-imprimir" role="group" aria-label="Período">
          {PERIODOS.map((p) => (
            <button key={p.id} className={`filtro ${periodoId === p.id ? 'filtro-ativo' : ''}`}
                    aria-pressed={periodoId === p.id} onClick={() => setPeriodoId(p.id)}>
              {p.rotulo}
            </button>
          ))}
        </div>
        <p className="linha-secundaria">
          Período de {formatarData(periodo.inicio)} a {formatarData(periodo.fim)}. Só números agregados.
        </p>
      </section>

      <Quadro id="triagem" titulo="Triagem: volume e espera" buscar={relatoriosApi.triagem} {...comum}
              nota="Espera: da abertura da triagem até o médico chamar o paciente."
              csv={(d) => baixarCsv(arquivo('triagem'),
                ['Dia', 'Triagens', 'Crítico', 'Alto', 'Médio', 'Baixo', 'Sem classificação', 'Espera média (min)'],
                d.porDia.map((l) => [formatarData(l.dia), l.quantidade, l.critico, l.alto, l.medio, l.baixo,
                  l.semClassificacao, l.esperaMediaMinutos]))}>
        {(d) => (
          <>
            <Indicadores itens={[['Triagens no período', numero(d.total)],
              ['Espera média', numero(d.esperaMediaMinutos, ' min')]]} />
            <div className="graficos">
              <Barras titulo="Triagens por risco" eixo="nome" rotulos cores={CORES_RISCO}
                      dados={d.porRisco.map((r) => ({ ...r, nome: rotuloRisco(r.risco) }))}
                      series={[{ chave: 'quantidade', nome: 'Triagens' }]} />
              <Barras titulo="Triagens por dia" eixo="nome"
                      dados={d.porDia.map((l) => ({ ...l, nome: diaCurto(l.dia) }))}
                      series={[{ chave: 'quantidade', nome: 'Triagens' }]} />
            </div>
            <Tabela linhas={d.porRisco} colunas={[
              ['Risco', (r) => rotuloRisco(r.risco)],
              ['Triagens', (r) => r.quantidade],
              ['Espera média', (r) => numero(r.esperaMediaMinutos, ' min')],
            ]} />
          </>
        )}
      </Quadro>

      <Quadro id="leitos" titulo="Leitos: ocupação e internação" buscar={relatoriosApi.leitos} {...comum}
              nota="Ocupação média: tempo com paciente sobre o tempo disponível. Permanência: altas do período."
              csv={(d) => baixarCsv(arquivo('leitos'),
                ['Setor', 'Leitos', 'Ocupação média (%)', 'Internações', 'Permanência média (h)'],
                d.porSetor.map((s) => [ROTULO_SETOR[s.setor], s.leitos, s.ocupacaoMedia, s.internacoes,
                  s.permanenciaMediaHoras]))}>
        {(d) => (
          <>
            <Indicadores itens={[['Ocupação média', numero(d.ocupacaoMedia, '%')], ['Internações', numero(d.internacoes)],
              ['Altas', numero(d.altas)], ['Permanência média', numero(d.permanenciaMediaHoras, ' h')],
              ['Alertas críticos', numero(d.alertasCriticos)], ['Alertas de atenção', numero(d.alertasAtencao)]]} />
            <Linha titulo="Ocupação por dia (%)" eixo="nome" chave="ocupacao" nome="Ocupação" unidade="%"
                   dados={d.porDia.map((l) => ({ ...l, nome: diaCurto(l.dia) }))} />
            <Tabela linhas={d.porSetor} colunas={[
              ['Setor', (s) => ROTULO_SETOR[s.setor]],
              ['Leitos', (s) => s.leitos],
              ['Ocupação média', (s) => numero(s.ocupacaoMedia, '%')],
              ['Internações', (s) => s.internacoes],
              ['Permanência média', (s) => numero(s.permanenciaMediaHoras, ' h')],
            ]} />
          </>
        )}
      </Quadro>

      <Quadro id="consultas" titulo="Consultas e absenteísmo" buscar={relatoriosApi.comparecimento} {...comum}
              nota="Absenteísmo: faltas entre as consultas que já têm resultado."
              csv={(d) => baixarCsv(arquivo('comparecimento'),
                ['Médico', 'Especialidade', 'Agendadas', 'Presentes', 'Faltas', 'Canceladas', 'Absenteísmo (%)'],
                d.map((l) => [l.medicoNome, l.especialidade, l.agendadas, l.presentes, l.faltas, l.canceladas,
                  l.absenteismo]))}>
        {(d) => {
          const soma = (c) => d.reduce((t, l) => t + l[c], 0);
          const presentes = soma('presentes');
          const faltas = soma('faltas');
          return (
            <>
              <Rosca titulo="Comparecimento" fatias={[
                { nome: 'Compareceram', valor: presentes },
                { nome: 'Faltaram', valor: faltas },
                { nome: 'Ainda por acontecer', valor: Math.max(0, soma('agendadas') - presentes - faltas) },
              ]} />
              <Tabela linhas={d} vazio="Nenhuma consulta no período." colunas={[
                ['Médico', (l) => l.medicoNome],
                ['Especialidade', (l) => l.especialidade ?? '—'],
                ['Agendadas', (l) => l.agendadas],
                ['Presentes', (l) => l.presentes],
                ['Faltas', (l) => l.faltas],
                ['Canceladas', (l) => l.canceladas],
                ['Absenteísmo', (l) => numero(l.absenteismo, '%')],
              ]} />
            </>
          );
        }}
      </Quadro>

      {podeVerRelatorioDePlantoes(usuarioLogado.perfil) && (
        <Quadro id="plantoes" titulo="Plantões e presença da equipe" buscar={relatoriosApi.plantoes} {...comum}
                nota="Horas cumpridas contam só dentro do horário escalado. Atraso: entrada mais de 15 minutos depois."
                csv={(d) => baixarCsv(arquivo('plantoes'),
                  ['Profissional', 'Perfil', 'Plantões', 'Horas escaladas', 'Horas cumpridas', 'Atrasos', 'Ausências'],
                  d.map((l) => [l.profissionalNome, ROTULO_PERFIL[l.perfil], l.plantoes, l.horasEscaladas,
                    l.horasCumpridas, l.atrasos, l.ausencias]))}>
          {(d) => (
            <>
              {d.length > 0 && (
                <Barras titulo="Horas por profissional" eixo="profissionalNome" dados={d}
                        series={[{ chave: 'horasEscaladas', nome: 'Escaladas' },
                          { chave: 'horasCumpridas', nome: 'Cumpridas' }]} />
              )}
              <Tabela linhas={d} vazio="Nenhum plantão no período." colunas={[
                ['Profissional', (l) => l.profissionalNome],
                ['Perfil', (l) => ROTULO_PERFIL[l.perfil]],
                ['Plantões', (l) => l.plantoes],
                ['Horas escaladas', (l) => numero(l.horasEscaladas)],
                ['Horas cumpridas', (l) => numero(l.horasCumpridas)],
                ['Atrasos', (l) => l.atrasos],
                ['Ausências', (l) => l.ausencias],
              ]} />
            </>
          )}
        </Quadro>
      )}

      <Quadro id="produtividade" titulo="Produtividade por profissional" buscar={buscarProdutividade} {...comum}
              nota="Triagens avaliadas, consultas registradas, exames pedidos e prescrições."
              csv={(d) => baixarCsv(arquivo('produtividade'),
                ['Profissional', 'Triagens avaliadas', 'Consultas', 'Exames', 'Prescrições'],
                d.map((l) => [l.nome, l.triagens, l.consultas, l.exames, l.prescricoes]))}>
        {(d) => (
          <>
            {d.some((l) => l.consultas + l.exames + l.prescricoes > 0) && (
              <Barras titulo="Registros no prontuário" eixo="nome" empilhar
                      dados={d.filter((l) => l.consultas + l.exames + l.prescricoes > 0)}
                      series={[{ chave: 'consultas', nome: 'Consultas', cor: SERIES[0] },
                        { chave: 'exames', nome: 'Exames', cor: SERIES[1] },
                        { chave: 'prescricoes', nome: 'Prescrições', cor: SERIES[2] }]} />
            )}
            <Tabela linhas={d} colunas={[
              ['Profissional', (l) => l.nome ?? '—'],
              ['Triagens avaliadas', (l) => l.triagens],
              ['Consultas', (l) => l.consultas],
              ['Exames', (l) => l.exames],
              ['Prescrições', (l) => l.prescricoes],
            ]} />
          </>
        )}
      </Quadro>

      <Quadro id="pacientes" titulo="Cadastros de pacientes" buscar={relatoriosApi.pacientes} {...comum}
              nota="O paciente é único na rede: estes números são de todas as unidades."
              csv={(d) => baixarCsv(arquivo('cadastros'), ['Grupo', 'Valor', 'Pacientes'], [
                ...d.porMes.map((m) => ['Mês do cadastro', mesCurto(m.mes), m.quantidade]),
                ...d.porFaixaEtaria.map((f) => ['Faixa etária', f.faixa, f.quantidade]),
              ])}>
        {(d) => (
          <>
            <Indicadores itens={[['Pacientes cadastrados', numero(d.total)],
              ['Novos no período', numero(d.novosNoPeriodo)]]} />
            <div className="graficos">
              <Barras titulo="Cadastros por mês (12 meses)" eixo="nome"
                      dados={d.porMes.map((m) => ({ ...m, nome: mesCurto(m.mes) }))}
                      series={[{ chave: 'quantidade', nome: 'Cadastros' }]} />
              <Barras titulo="Pacientes por faixa etária" eixo="faixa" dados={d.porFaixaEtaria} rotulos
                      series={[{ chave: 'quantidade', nome: 'Pacientes' }]} />
            </div>
            <Tabela linhas={d.porFaixaEtaria} colunas={[
              ['Faixa etária', (f) => f.faixa],
              ['Pacientes', (f) => numero(f.quantidade)],
            ]} />
          </>
        )}
      </Quadro>
    </main>
  );
}

/**
 * Junta o prontuário (record-service) com as triagens avaliadas (triage-service).
 * Se um dos dois estiver fora do ar, o quadro mostra o erro em vez de números pela metade.
 */
async function buscarProdutividade(periodo) {
  const [prontuario, triagem] = await Promise.all([
    relatoriosApi.produtividade(periodo), relatoriosApi.triagem(periodo)]);
  const linhas = prontuario.map((p) => ({ ...p, triagens: 0 }));
  for (const t of triagem.porProfissional) {
    const linha = linhas.find((l) => (t.profissionalId ? l.profissionalId === t.profissionalId : l.nome === t.nome));
    if (linha) linha.triagens += t.avaliadas;
    else {
      linhas.push({ profissionalId: t.profissionalId, nome: t.nome, triagens: t.avaliadas,
        consultas: 0, exames: 0, prescricoes: 0 });
    }
  }
  const total = (l) => l.triagens + l.consultas + l.exames + l.prescricoes;
  return linhas.sort((a, b) => total(b) - total(a));
}
