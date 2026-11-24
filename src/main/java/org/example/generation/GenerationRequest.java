package org.example.generation;

import jakarta.validation.constraints.NotBlank;

public record GenerationRequest(
        @NotBlank String subject,
        @NotBlank String textbook,
        @NotBlank String grade,
        @NotBlank String topic,
        String objective,
        @NotBlank String type
) {}
