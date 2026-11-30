package com.healthsys.patient.exportacao;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

/**
 * Base dos PDFs do serviço: página A4, título, seções, tabelas e, em todas as páginas, o rodapé que
 * registra quem gerou o documento e avisa que ele contém dados sensíveis (LGPD).
 */
final class DocumentoPdf {

    static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final Color DESTAQUE = new Color(0x0F, 0x76, 0x6E);
    private static final Color FUNDO = new Color(0xEE, 0xF4, 0xF3);
    private static final Color BORDA = new Color(0xCF, 0xD8, 0xDC);

    private static final Font TITULO = new Font(Font.HELVETICA, 16, Font.BOLD, DESTAQUE);
    private static final Font SECAO = new Font(Font.HELVETICA, 12, Font.BOLD, DESTAQUE);
    private static final Font NORMAL = new Font(Font.HELVETICA, 9, Font.NORMAL, Color.BLACK);
    private static final Font NEGRITO = new Font(Font.HELVETICA, 9, Font.BOLD, Color.BLACK);
    private static final Font PEQUENA = new Font(Font.HELVETICA, 8, Font.NORMAL, Color.DARK_GRAY);

    private final Document documento;

    private DocumentoPdf(Document documento) {
        this.documento = documento;
    }

    static byte[] gerar(String titulo, String geradoPor, LocalDateTime agora, Consumer<DocumentoPdf> conteudo) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        Document documento = new Document(PageSize.A4, 40, 40, 40, 54);
        String rodape = "Gerado por " + (geradoPor == null ? "usuário não identificado" : geradoPor) + " em "
                + agora.format(DATA_HORA) + " — contém dados pessoais sensíveis (LGPD)";
        try {
            PdfWriter escritor = PdfWriter.getInstance(documento, saida);
            escritor.setPageEvent(new Rodape(rodape));
            documento.open();
            documento.add(new Paragraph("HealthSys", PEQUENA));
            Paragraph cabecalho = new Paragraph(titulo, TITULO);
            cabecalho.setSpacingAfter(6);
            documento.add(cabecalho);
            conteudo.accept(new DocumentoPdf(documento));
            documento.close();
        } catch (Exception e) {
            throw new IllegalStateException("Não foi possível gerar o PDF", e);
        }
        return saida.toByteArray();
    }

    void secao(String nome) {
        Paragraph p = new Paragraph(nome, SECAO);
        p.setSpacingBefore(12);
        p.setSpacingAfter(4);
        adicionar(p);
    }

    void texto(String texto) {
        adicionar(new Paragraph(texto, NORMAL));
    }

    /** Duas colunas: rótulo e valor. */
    void campos(List<String[]> linhas) {
        PdfPTable tabela = novaTabela(new float[]{1, 3});
        for (String[] linha : linhas) {
            tabela.addCell(celula(linha[0], NEGRITO, FUNDO));
            tabela.addCell(celula(linha[1], NORMAL, null));
        }
        adicionar(tabela);
    }

    /** Tabela com cabeçalho (repetido a cada página). Sem linhas, mostra a mensagem. */
    void tabela(float[] larguras, String[] titulos, List<String[]> linhas, String semRegistros) {
        if (linhas.isEmpty()) {
            texto(semRegistros);
            return;
        }
        PdfPTable tabela = novaTabela(larguras);
        for (String t : titulos) {
            tabela.addCell(celula(t, NEGRITO, FUNDO));
        }
        tabela.setHeaderRows(1);
        for (String[] linha : linhas) {
            for (String valor : linha) {
                tabela.addCell(celula(valor, NORMAL, null));
            }
        }
        adicionar(tabela);
    }

    private static PdfPTable novaTabela(float[] larguras) {
        PdfPTable tabela = new PdfPTable(larguras);
        tabela.setWidthPercentage(100);
        tabela.setSpacingBefore(4);
        // Um texto longo (ex.: observações) pode continuar na página seguinte.
        tabela.setSplitLate(false);
        return tabela;
    }

    private static PdfPCell celula(String valor, Font fonte, Color fundo) {
        PdfPCell celula = new PdfPCell(new Phrase(valor == null || valor.isBlank() ? "—" : valor, fonte));
        celula.setPadding(4);
        celula.setBorderColor(BORDA);
        if (fundo != null) {
            celula.setBackgroundColor(fundo);
        }
        return celula;
    }

    private void adicionar(Element elemento) {
        try {
            documento.add(elemento);
        } catch (Exception e) {
            throw new IllegalStateException("Não foi possível gerar o PDF", e);
        }
    }

    private static final class Rodape extends PdfPageEventHelper {
        private final String texto;

        private Rodape(String texto) {
            this.texto = texto;
        }

        @Override
        public void onEndPage(PdfWriter escritor, Document documento) {
            float y = documento.bottom() - 22;
            ColumnText.showTextAligned(escritor.getDirectContent(), Element.ALIGN_LEFT,
                    new Phrase(texto, PEQUENA), documento.left(), y, 0);
            ColumnText.showTextAligned(escritor.getDirectContent(), Element.ALIGN_RIGHT,
                    new Phrase("Página " + escritor.getPageNumber(), PEQUENA), documento.right(), y - 12, 0);
        }
    }
}
