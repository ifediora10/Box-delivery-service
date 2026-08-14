package com.assessment.boxdelivery.service;

import com.assessment.boxdelivery.exception.BusinessRuleException;
import com.assessment.boxdelivery.exception.DuplicateResourceException;
import com.assessment.boxdelivery.exception.ResourceNotFoundException;
import com.assessment.boxdelivery.model.Box;
import com.assessment.boxdelivery.model.BoxState;
import com.assessment.boxdelivery.model.Item;
import com.assessment.boxdelivery.repository.BoxRepository;
import com.assessment.boxdelivery.web.dto.CreateBoxRequest;
import com.assessment.boxdelivery.web.dto.ItemRequest;
import com.assessment.boxdelivery.web.dto.ItemResponse;
import com.assessment.boxdelivery.web.dto.LoadItemsRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BoxServiceTest {

    private static final String TXREF = "BOX-TEST-1";

    @Mock
    private BoxRepository boxRepository;

    @InjectMocks
    private BoxService boxService;

    private Box box(int weightLimit, int battery, BoxState state) {
        Box box = new Box(TXREF, weightLimit, battery, state);
        box.setId(1L);
        return box;
    }

    private LoadItemsRequest load(int... weights) {
        List<ItemRequest> items = new java.util.ArrayList<>();
        for (int i = 0; i < weights.length; i++) {
            items.add(new ItemRequest("Item_" + i, weights[i], "CODE_" + i));
        }
        return new LoadItemsRequest(items);
    }

    @Test
    @DisplayName("creating a box with an existing txref is rejected")
    void duplicateTxrefIsRejected() {
        when(boxRepository.existsByTxref(TXREF)).thenReturn(true);

        assertThatThrownBy(() -> boxService.createBox(new CreateBoxRequest(TXREF, 500, 100, null)))
                .isInstanceOf(DuplicateResourceException.class);

        verify(boxRepository, never()).save(any());
    }

    @Test
    @DisplayName("a new box defaults to IDLE when no state is supplied")
    void newBoxDefaultsToIdle() {
        when(boxRepository.existsByTxref(TXREF)).thenReturn(false);
        when(boxRepository.save(any(Box.class))).thenAnswer(call -> call.getArgument(0));

        var response = boxService.createBox(new CreateBoxRequest(TXREF, 400, 80, null));

        assertThat(response.state()).isEqualTo(BoxState.IDLE);
        assertThat(response.remainingCapacity()).isEqualTo(400);
    }

    @Test
    @DisplayName("loading within the weight limit succeeds and moves the box to LOADING")
    void loadingWithinLimitSucceeds() {
        Box box = box(500, 100, BoxState.IDLE);
        when(boxRepository.findByTxref(TXREF)).thenReturn(Optional.of(box));

        List<ItemResponse> loaded = boxService.loadItems(TXREF, load(150, 100));

        assertThat(loaded).hasSize(2);
        assertThat(box.loadedWeight()).isEqualTo(250);
        assertThat(box.getState()).isEqualTo(BoxState.LOADING);
        verify(boxRepository).saveAndFlush(box);
    }

    @Test
    @DisplayName("a box loaded to its exact limit moves to LOADED")
    void loadingToExactLimitMarksBoxLoaded() {
        Box box = box(300, 100, BoxState.IDLE);
        when(boxRepository.findByTxref(TXREF)).thenReturn(Optional.of(box));

        boxService.loadItems(TXREF, load(200, 100));

        assertThat(box.getState()).isEqualTo(BoxState.LOADED);
        assertThat(box.remainingCapacity()).isZero();
    }

    @Test
    @DisplayName("a box cannot be loaded beyond its weight limit")
    void loadingBeyondWeightLimitIsRejected() {
        Box box = box(500, 100, BoxState.IDLE);
        when(boxRepository.findByTxref(TXREF)).thenReturn(Optional.of(box));

        assertThatThrownBy(() -> boxService.loadItems(TXREF, load(300, 250)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("exceeds the remaining capacity");

        assertThat(box.getItems()).isEmpty();
        verify(boxRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("remaining capacity accounts for items already on board")
    void loadingConsidersExistingItems() {
        Box box = box(500, 100, BoxState.LOADING);
        box.addItem(new Item("Already_Here", 400, "EXIST_1"));
        when(boxRepository.findByTxref(TXREF)).thenReturn(Optional.of(box));

        assertThatThrownBy(() -> boxService.loadItems(TXREF, load(150)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("free 100g");
    }

    @Test
    @DisplayName("a box below 25% battery cannot be loaded")
    void loadingWithLowBatteryIsRejected() {
        Box box = box(500, 24, BoxState.IDLE);
        when(boxRepository.findByTxref(TXREF)).thenReturn(Optional.of(box));

        assertThatThrownBy(() -> boxService.loadItems(TXREF, load(50)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("at least 25% is required");

        verify(boxRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("a box already out on delivery cannot be loaded")
    void loadingABoxInFlightIsRejected() {
        Box box = box(500, 90, BoxState.DELIVERING);
        when(boxRepository.findByTxref(TXREF)).thenReturn(Optional.of(box));

        assertThatThrownBy(() -> boxService.loadItems(TXREF, load(50)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("must be IDLE or LOADING");
    }

    @Test
    @DisplayName("an unknown txref returns a not-found error")
    void unknownBoxIsRejected() {
        when(boxRepository.findByTxref("NOPE")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> boxService.getBatteryLevel("NOPE"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("available boxes exclude any box with no room left")
    void availableBoxesExcludeFullBoxes() {
        Box roomy = new Box("BOX-A", 500, 100, BoxState.IDLE);
        Box full = new Box("BOX-B", 200, 100, BoxState.LOADING);
        full.addItem(new Item("Filler", 200, "FILL_1"));

        when(boxRepository.findByStateInAndBatteryCapacityGreaterThanEqual(anyList(), anyInt()))
                .thenReturn(List.of(roomy, full));

        var available = boxService.findAvailableForLoading();

        assertThat(available).hasSize(1);
        assertThat(available.get(0).txref()).isEqualTo("BOX-A");
    }
}
