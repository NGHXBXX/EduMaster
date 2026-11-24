package org.example.generation;

import jakarta.validation.Valid;
import org.example.generation.GenerationService.GeneratedMaterial;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/generations")
public class GenerationController {
    private final GenerationService service;

    public GenerationController(GenerationService service) {
        this.service = service;
    }

    @PostMapping
    public GenerationResponse generate(@Valid @RequestBody GenerationRequest request) {
        GeneratedMaterial material = service.generate(request);
        return new GenerationResponse(request.type(), material.questions(), material.answers(), material.fullContent());
    }

    public record GenerationResponse(String type, String questions, String answers, String content) {}
}
