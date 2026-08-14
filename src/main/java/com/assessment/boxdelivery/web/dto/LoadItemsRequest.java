package com.assessment.boxdelivery.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record LoadItemsRequest(

        @NotEmpty(message = "at least one item is required")
        @Valid
        List<ItemRequest> items) {
}
