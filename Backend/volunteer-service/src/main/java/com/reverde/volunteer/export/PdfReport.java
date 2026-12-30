package com.reverde.volunteer.export;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** Draws one table as an A4 landscape PDF. The embedded DejaVu Sans font covers French and Arabic names. */
public final class PdfReport {
    public record Column(String title, float width) { }

    private static final Color GREEN = new Color(0x2F, 0x5D, 0x46);
    private static final Color STRIPE = new Color(0xF3, 0xF7, 0xF1);
    private static final Color LINE = new Color(0xD5, 0xDD, 0xD2);
    private static final Color GREY = new Color(0x66, 0x70, 0x68);
    private static final BaseFont BASE = loadFont();

    private PdfReport() { }

    /** filters describes the search shown in the report, empty when the list is complete. */
    public static byte[] table(String title, String filters, List<Column> columns, List<List<String>> rows) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4.rotate(), 36, 36, 36, 44);
        PdfWriter writer = PdfWriter.getInstance(document, out);
        writer.setPageEvent(new PageNumber());
        document.addTitle(title);
        document.addCreator("ReVerde");
        document.open();
        document.add(new Paragraph("ReVerde | " + title, new Font(BASE, 16, Font.NORMAL, GREEN)));
        String when = ZonedDateTime.now(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'"));
        PdfPTable summary = new PdfPTable(1);
        summary.setWidthPercentage(100);
        summary.setSpacingBefore(4);
        summary.setSpacingAfter(10);
        PdfPCell line = cell(when + "  |  " + rows.size() + (rows.size() == 1 ? " record" : " records")
            + (filters.isBlank() ? "" : "  |  " + filters), GREY, 9);
        line.setBorder(0);
        line.setPadding(0);
        summary.addCell(line);
        document.add(summary);

        float[] widths = new float[columns.size()];
        for (int i = 0; i < widths.length; i++) widths[i] = columns.get(i).width();
        PdfPTable table = new PdfPTable(widths);
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        for (Column column : columns) {
            PdfPCell header = cell(column.title(), Color.WHITE, 9);
            header.setBackgroundColor(GREEN);
            table.addCell(header);
        }
        for (int i = 0; i < rows.size(); i++) {
            for (String value : rows.get(i)) {
                PdfPCell cell = cell(value == null || value.isBlank() ? "-" : value, Color.BLACK, 9);
                if (i % 2 == 1) cell.setBackgroundColor(STRIPE);
                table.addCell(cell);
            }
        }
        if (rows.isEmpty()) {
            PdfPCell empty = cell("No record matches this search.", GREY, 9);
            empty.setColspan(columns.size());
            table.addCell(empty);
        }
        document.add(table);
        document.close();
        return out.toByteArray();
    }

    /** Sends the file as a download that is never cached: the data changes and may be personal. */
    public static ResponseEntity<byte[]> download(String fileName, byte[] pdf) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fileName).build().toString())
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(pdf);
    }

    private static PdfPCell cell(String text, Color color, float size) {
        PdfPCell cell = new PdfPCell(new Phrase(text, new Font(BASE, size, Font.NORMAL, color)));
        cell.setPadding(5);
        cell.setBorderColor(LINE);
        if (text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.ARABIC)) {
            cell.setRunDirection(PdfWriter.RUN_DIRECTION_RTL); // joins the letters and writes them right to left
        }
        return cell;
    }

    private static BaseFont loadFont() {
        try (InputStream font = PdfReport.class.getResourceAsStream("/fonts/DejaVuSans.ttf")) {
            if (font == null) throw new IOException("fonts/DejaVuSans.ttf is missing");
            return BaseFont.createFont("DejaVuSans.ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, font.readAllBytes(), null);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static final class PageNumber extends PdfPageEventHelper {
        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_RIGHT,
                new Phrase("Page " + writer.getPageNumber(), new Font(BASE, 8, Font.NORMAL, GREY)),
                document.right(), document.bottom() - 18, 0);
        }
    }
}
