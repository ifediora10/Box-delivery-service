package com.assessment.boxdelivery.web.dto;

import com.assessment.boxdelivery.model.BoxState;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateBoxRequest(

        @NotBlank
        @Size(max = 20, message = "txref cannot be longer than 20 characters")
        String txref,

        @NotNull
        @Min(value = 1, message = "weightLimit must be at least 1 gram")
        @Max(value = 500, message = "weightLimit cannot exceed 500 grams")
        Integer weightLimit,

        @NotNull
        @Min(value = 0)
        @Max(value = 100, message = "batteryCapacity is a percentage between 0 and 100")
        Integer batteryCapacity,

        BoxState state) {
}
