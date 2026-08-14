package com.assessment.boxdelivery.web;

import com.assessment.boxdelivery.service.BoxService;
import com.assessment.boxdelivery.web.dto.BatteryResponse;
import com.assessment.boxdelivery.web.dto.BoxResponse;
import com.assessment.boxdelivery.web.dto.CreateBoxRequest;
import com.assessment.boxdelivery.web.dto.ItemResponse;
import com.assessment.boxdelivery.web.dto.LoadItemsRequest;
import com.assessment.boxdelivery.web.dto.UpdateStateRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/boxes")
public class BoxController {

    private final BoxService boxService;

    public BoxController(BoxService boxService) {
        this.boxService = boxService;
    }

    /** Register a new box. */
    @PostMapping
    public ResponseEntity<BoxResponse> createBox(@Valid @RequestBody CreateBoxRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(boxService.createBox(request));
    }

    /** List the whole fleet. */
    @GetMapping
    public List<BoxResponse> listBoxes() {
        return boxService.findAll();
    }

    /** Boxes that can currently accept items. */
    @GetMapping("/available")
    public List<BoxResponse> availableBoxes() {
        return boxService.findAvailableForLoading();
    }

    /** Load a box with one or more items. */
    @PostMapping("/{txref}/items")
    public ResponseEntity<List<ItemResponse>> loadItems(@PathVariable String txref,
                                                       @Valid @RequestBody LoadItemsRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(boxService.loadItems(txref, request));
    }

    /** Items currently loaded on a box. */
    @GetMapping("/{txref}/items")
    public List<ItemResponse> loadedItems(@PathVariable String txref) {
        return boxService.getLoadedItems(txref);
    }

    /** Battery level for a box. */
    @GetMapping("/{txref}/battery")
    public BatteryResponse batteryLevel(@PathVariable String txref) {
        return boxService.getBatteryLevel(txref);
    }

    /** Move a box to the next stage of its delivery lifecycle. */
    @PatchMapping("/{txref}/state")
    public BoxResponse updateState(@PathVariable String txref, @Valid @RequestBody UpdateStateRequest request) {
        return boxService.updateState(txref, request.state());
    }
}
