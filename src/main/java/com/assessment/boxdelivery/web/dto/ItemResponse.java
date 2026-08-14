package com.assessment.boxdelivery.web.dto;

import com.assessment.boxdelivery.model.Item;

public record ItemResponse(Long id, String name, int weight, String code) {

    public static ItemResponse from(Item item) {
        return new ItemResponse(item.getId(), item.getName(), item.getWeight(), item.getCode());
    }
}
