import {
  Bar, BarChart, CartesianGrid, Cell, LabelList, Legend, Line, LineChart, Pie, PieChart,
  ResponsiveContainer, Tooltip, XAxis, YAxis,
} from 'recharts';

// Cores definidas em styles.css (claro e escuro). As três séries passam no validador de daltonismo.
export const SERIES = ['var(--serie-1)', 'var(--serie-2)', 'var(--serie-3)'];

const EIXO = { tick: { fill: 'var(--texto-suave)', fontSize: 12 }, axisLine: { stroke: 'var(--borda)' }, tickLine: false };
const DICA = {
  contentStyle: { background: 'var(--cartao)', border: '1px solid var(--borda)', borderRadius: 8, color: 'var(--texto)' },
  labelStyle: { color: 'var(--texto)', fontWeight: 600 },
  itemStyle: { color: 'var(--texto)' },
  cursor: { fill: 'var(--borda)', fillOpacity: 0.35 },
};
const GRADE = <CartesianGrid vertical={false} stroke="var(--borda)" />;
const LEGENDA = <Legend iconType="square" formatter={(v) => <span style={{ color: 'var(--texto-suave)' }}>{v}</span>} />;

export const numero = (v, sufixo = '') =>
  (v === null || v === undefined ? '—' : `${v.toLocaleString('pt-BR', { maximumFractionDigits: 1 })}${sufixo}`);

/** Números de destaque no topo de um quadro. */
export function Indicadores({ itens }) {
  return (
    <div className="indicadores">
      {itens.map(([rotulo, valor]) => (
        <div key={rotulo} className="indicador">
          <span className="indicador-valor">{valor}</span>
          <span className="linha-secundaria">{rotulo}</span>
        </div>
      ))}
    </div>
  );
}

function Moldura({ titulo, altura = 220, children }) {
  return (
    <figure className="grafico">
      <figcaption className="subtitulo-aba">{titulo}</figcaption>
      <ResponsiveContainer width="100%" height={altura}>{children}</ResponsiveContainer>
    </figure>
  );
}

/**
 * Barras. series: [{ chave, nome, cor }]. Com uma série só, o título já diz o que é (sem legenda).
 * "cores" pinta cada barra de uma cor (o nome continua no eixo, então a cor não é a única pista).
 */
export function Barras({ titulo, dados, eixo, series, cores, empilhar = false, rotulos = false }) {
  return (
    <Moldura titulo={titulo}>
      <BarChart data={dados} margin={{ top: 16, right: 8, left: -16, bottom: 0 }} barGap={2}>
        {GRADE}
        <XAxis dataKey={eixo} {...EIXO} interval="preserveStartEnd" />
        <YAxis allowDecimals={false} {...EIXO} />
        <Tooltip {...DICA} />
        {series.length > 1 && LEGENDA}
        {series.map((s, i) => (
          <Bar key={s.chave} dataKey={s.chave} name={s.nome} fill={s.cor ?? SERIES[i]} maxBarSize={36}
               stackId={empilhar ? 'pilha' : undefined} stroke={empilhar ? 'var(--cartao)' : undefined}
               radius={empilhar ? 0 : [4, 4, 0, 0]} isAnimationActive={false}>
            {cores && dados.map((d, j) => <Cell key={d[eixo]} fill={cores[j]} />)}
            {rotulos && <LabelList dataKey={s.chave} position="top" fill="var(--texto)" fontSize={12} />}
          </Bar>
        ))}
      </BarChart>
    </Moldura>
  );
}

export function Linha({ titulo, dados, eixo, chave, nome, unidade = '' }) {
  return (
    <Moldura titulo={titulo}>
      <LineChart data={dados} margin={{ top: 8, right: 12, left: -16, bottom: 0 }}>
        {GRADE}
        <XAxis dataKey={eixo} {...EIXO} interval="preserveStartEnd" minTickGap={16} />
        <YAxis domain={[0, 100]} unit={unidade} {...EIXO} />
        <Tooltip {...DICA} cursor={{ stroke: 'var(--texto-suave)' }} formatter={(v) => `${numero(v)}${unidade}`} />
        <Line dataKey={chave} name={nome} stroke={SERIES[0]} strokeWidth={2} isAnimationActive={false}
              dot={dados.length <= 31 ? { r: 3 } : false} activeDot={{ r: 5 }} />
      </LineChart>
    </Moldura>
  );
}

/** Rosca com legenda; os valores também aparecem na legenda e na tabela. */
export function Rosca({ titulo, fatias }) {
  const total = fatias.reduce((t, f) => t + f.valor, 0);
  if (total === 0) return null; // a tabela abaixo já avisa que não há nada no período
  const comTotal = fatias.map((f) => ({ ...f, nome: `${f.nome}: ${f.valor} (${numero((f.valor * 100) / total, '%')})` }));
  return (
    <Moldura titulo={titulo}>
      <PieChart>
        <Pie data={comTotal} dataKey="valor" nameKey="nome" innerRadius="55%" outerRadius="85%"
             stroke="var(--cartao)" strokeWidth={2} isAnimationActive={false}>
          {comTotal.map((f, i) => <Cell key={f.nome} fill={SERIES[i]} />)}
        </Pie>
        <Tooltip {...DICA} />
        {LEGENDA}
      </PieChart>
    </Moldura>
  );
}

/** Tabela com os mesmos números dos gráficos. colunas: [rótulo, função(linha)]. */
export function Tabela({ colunas, linhas, vazio = 'Nada registrado no período.' }) {
  if (linhas.length === 0) return <p className="vazio">{vazio}</p>;
  return (
    <div className="tabela-rolagem">
      <table className="tabela">
        <thead><tr>{colunas.map(([rotulo]) => <th key={rotulo}>{rotulo}</th>)}</tr></thead>
        <tbody>
          {linhas.map((l, i) => (
            <tr key={i}>{colunas.map(([rotulo, valor]) => <td key={rotulo}>{valor(l)}</td>)}</tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
