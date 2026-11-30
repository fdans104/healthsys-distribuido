// Regras de upload conferidas já na tela, para avisar antes de enviar.
// Quem garante é o servidor (patient-service), que confere o conteúdo do arquivo.

const TAMANHO_MAXIMO = 5 * 1024 * 1024;
const IMAGENS = ['image/png', 'image/jpeg'];

export const ACEITA_IMAGEM = '.png,.jpg,.jpeg,image/png,image/jpeg';
export const ACEITA_DOCUMENTO = `.pdf,application/pdf,${ACEITA_IMAGEM}`;

/** Devolve a mensagem de erro, ou '' se o arquivo pode ser enviado. */
export function validarArquivo(arquivo, { somenteImagem = false } = {}) {
  if (!arquivo) return 'Escolha um arquivo.';
  if (arquivo.size > TAMANHO_MAXIMO) return 'O arquivo passa do limite de 5 MB.';
  const aceitos = somenteImagem ? IMAGENS : [...IMAGENS, 'application/pdf'];
  // Alguns sistemas não informam o tipo: nesse caso quem decide é o servidor.
  if (arquivo.type && !aceitos.includes(arquivo.type)) {
    return somenteImagem ? 'A foto precisa ser uma imagem PNG ou JPEG.' : 'Envie um arquivo PDF, PNG ou JPEG.';
  }
  return '';
}
