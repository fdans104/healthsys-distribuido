// CSV gerado no navegador, para abrir direto no Excel em português:
// UTF-8 com BOM (acentos), separador ";" e linhas terminadas em CRLF.

/** Texto começado por =, +, - ou @ viraria fórmula na planilha ("CSV injection"). */
function celula(valor) {
  if (valor === null || valor === undefined) return '';
  if (typeof valor === 'number') return String(valor).replace('.', ',');
  let texto = String(valor);
  if (/^[=+\-@\t\r]/.test(texto)) texto = `'${texto}`;
  return /[;"\r\n]/.test(texto) ? `"${texto.replaceAll('"', '""')}"` : texto;
}

export function montarCsv(cabecalho, linhas) {
  return `\uFEFF${[cabecalho, ...linhas].map((l) => l.map(celula).join(';')).join('\r\n')}\r\n`;
}

export function baixarCsv(nomeArquivo, cabecalho, linhas) {
  const endereco = URL.createObjectURL(new Blob([montarCsv(cabecalho, linhas)], { type: 'text/csv;charset=utf-8' }));
  const link = document.createElement('a');
  link.href = endereco;
  link.download = nomeArquivo;
  document.body.appendChild(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(endereco), 1000);
}
