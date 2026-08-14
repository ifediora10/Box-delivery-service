package com.assessment.boxdelivery.web.dto;

import com.assessment.boxdelivery.model.BoxState;
import jakarta.validation.constraints.NotNull;

public record UpdateStateRequest(@NotNull BoxState state) {
}
