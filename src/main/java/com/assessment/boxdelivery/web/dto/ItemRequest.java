package com.assessment.boxdelivery.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ItemRequest(

        @NotBlank
        @Size(max = 100)
        @Pattern(regexp = "^[A-Za-z0-9_-]+$",
                message = "name may only contain letters, numbers, hyphen and underscore")
        String name,

        @NotNull
        @Min(value = 1, message = "weight must be at least 1 gram")
        @Max(value = 500, message = "a single item cannot exceed 500 grams")
        Integer weight,

        @NotBlank
        @Size(max = 50)
        @Pattern(regexp = "^[A-Z0-9_]+$",
                message = "code may only contain upper case letters, numbers and underscore")
        String code) {
}
