package org.example.export;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/exports")
public class ExportController {
    private final ExportService service;

    public ExportController(ExportService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<byte[]> export(@Valid @RequestBody ExportRequest request) throws IOException {
        ExportFormat format = ExportFormat.from(request.format());
        String title = request.title() == null || request.title().isBlank() ? "教学内容" : request.title().trim();
        byte[] file = service.export(format, title, request.content());
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(title + "." + format.extension(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType(format.contentType()))
                .body(file);
    }

    public record ExportRequest(@NotBlank String content, @NotBlank String format, String title) {}
}
