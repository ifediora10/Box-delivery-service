package com.assessment.boxdelivery.web.dto;

import com.assessment.boxdelivery.model.Box;
import com.assessment.boxdelivery.model.BoxState;

public record BoxResponse(
        Long id,
        String txref,
        int weightLimit,
        int batteryCapacity,
        BoxState state,
        int loadedWeight,
        int remainingCapacity) {

    public static BoxResponse from(Box box) {
        return new BoxResponse(
                box.getId(),
                box.getTxref(),
                box.getWeightLimit(),
                box.getBatteryCapacity(),
                box.getState(),
                box.loadedWeight(),
                box.remainingCapacity());
    }
}
