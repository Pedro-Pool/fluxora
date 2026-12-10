package com.fluxora.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubtaskRequest(

        @NotBlank
        @Size(max = 150, message = "Title must have at most 150 characters")
        String title,

        @Size(max = 1000, message = "Description must have at most 1000 characters")
        String description
) {
}
