package org.example.export;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import org.jsoup.Jsoup;
import org.jsoup.helper.W3CDom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PdfExporter {
    private static final Logger log = LoggerFactory.getLogger(PdfExporter.class);
    private final File font;

    public PdfExporter(@Value("${export.pdf-font-path}") String fontPath) {
        this.font = new File(fontPath);
        if (!font.isFile()) log.warn("PDF 中文字体不存在：{}，中文可能无法显示", fontPath);
    }

    // PDF 由 Markdown 渲染出的 HTML 转换而来
    public byte[] export(String html) throws IOException {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            if (font.isFile()) builder.useFont(font, "CJK");
            builder.withW3cDocument(new W3CDom().fromJsoup(Jsoup.parse(html)), "/");
            builder.toStream(output);
            builder.run();
            return output.toByteArray();
        }
    }
}
