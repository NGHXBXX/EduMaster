package org.example.export;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Service;

@Service
public class ExportService {
    private final MarkdownRenderer markdownRenderer;
    private final PdfExporter pdfExporter;
    private final DocxExporter docxExporter;
    private final XlsxExporter xlsxExporter;

    public ExportService(MarkdownRenderer markdownRenderer, PdfExporter pdfExporter,
                         DocxExporter docxExporter, XlsxExporter xlsxExporter) {
        this.markdownRenderer = markdownRenderer;
        this.pdfExporter = pdfExporter;
        this.docxExporter = docxExporter;
        this.xlsxExporter = xlsxExporter;
    }

    public byte[] export(ExportFormat format, String title, String markdown) throws IOException {
        return switch (format) {
            case MARKDOWN -> markdown.getBytes(StandardCharsets.UTF_8);
            case HTML -> markdownRenderer.toHtmlDocument(title, markdown).getBytes(StandardCharsets.UTF_8);
            case PDF -> pdfExporter.export(markdownRenderer.toHtmlDocument(title, markdown));
            case DOC -> docxExporter.export(markdown);
            case EXCEL -> xlsxExporter.export(title, markdown);
        };
    }
}
