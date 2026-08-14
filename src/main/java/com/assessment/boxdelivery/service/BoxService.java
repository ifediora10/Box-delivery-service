package com.assessment.boxdelivery.service;

import com.assessment.boxdelivery.exception.BusinessRuleException;
import com.assessment.boxdelivery.exception.DuplicateResourceException;
import com.assessment.boxdelivery.exception.ResourceNotFoundException;
import com.assessment.boxdelivery.model.Box;
import com.assessment.boxdelivery.model.BoxState;
import com.assessment.boxdelivery.model.Item;
import com.assessment.boxdelivery.repository.BoxRepository;
import com.assessment.boxdelivery.web.dto.BatteryResponse;
import com.assessment.boxdelivery.web.dto.BoxResponse;
import com.assessment.boxdelivery.web.dto.CreateBoxRequest;
import com.assessment.boxdelivery.web.dto.ItemRequest;
import com.assessment.boxdelivery.web.dto.ItemResponse;
import com.assessment.boxdelivery.web.dto.LoadItemsRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BoxService {

    private static final List<BoxState> LOADABLE_STATES = List.of(BoxState.IDLE, BoxState.LOADING);

    private final BoxRepository boxRepository;

    public BoxService(BoxRepository boxRepository) {
        this.boxRepository = boxRepository;
    }

    @Transactional
    public BoxResponse createBox(CreateBoxRequest request) {
        if (boxRepository.existsByTxref(request.txref())) {
            throw new DuplicateResourceException("A box with txref '%s' already exists".formatted(request.txref()));
        }
        BoxState state = request.state() == null ? BoxState.IDLE : request.state();

        if (state == BoxState.LOADING && request.batteryCapacity() < Box.MIN_BATTERY_TO_LOAD) {
            throw new BusinessRuleException(batteryMessage(request.batteryCapacity()));
        }

        Box box = new Box(request.txref(), request.weightLimit(), request.batteryCapacity(), state);
        return BoxResponse.from(boxRepository.save(box));
    }

    @Transactional(readOnly = true)
    public List<BoxResponse> findAll() {
        return boxRepository.findAll().stream().map(BoxResponse::from).toList();
    }


    @Transactional
    public List<ItemResponse> loadItems(String txref, LoadItemsRequest request) {
        Box box = getBox(txref);

        if (!LOADABLE_STATES.contains(box.getState())) {
            throw new BusinessRuleException(
                    "Box '%s' is %s and cannot be loaded; it must be IDLE or LOADING"
                            .formatted(txref, box.getState()));
        }
        if (!box.hasEnoughBatteryToLoad()) {
            throw new BusinessRuleException(batteryMessage(box.getBatteryCapacity()));
        }

        int incomingWeight = request.items().stream().mapToInt(ItemRequest::weight).sum();
        if (incomingWeight > box.remainingCapacity()) {
            throw new BusinessRuleException(
                    "Load of %dg exceeds the remaining capacity of box '%s' (limit %dg, already loaded %dg, free %dg)"
                            .formatted(incomingWeight, txref, box.getWeightLimit(),
                                    box.loadedWeight(), box.remainingCapacity()));
        }

        request.items().forEach(item -> box.addItem(new Item(item.name(), item.weight(), item.code())));

        box.setState(box.remainingCapacity() == 0 ? BoxState.LOADED : BoxState.LOADING);

        boxRepository.saveAndFlush(box);

        return box.getItems().stream().map(ItemResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ItemResponse> getLoadedItems(String txref) {
        return getBox(txref).getItems().stream().map(ItemResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<BoxResponse> findAvailableForLoading() {
        return boxRepository
                .findByStateInAndBatteryCapacityGreaterThanEqual(LOADABLE_STATES, Box.MIN_BATTERY_TO_LOAD)
                .stream()
                .filter(Box::isAvailableForLoading)
                .map(BoxResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public BatteryResponse getBatteryLevel(String txref) {
        Box box = getBox(txref);
        return new BatteryResponse(box.getTxref(), box.getBatteryCapacity());
    }

    /**
     * Advances a box through its delivery lifecycle. Returning a box to IDLE unloads it, so the
     * same box can be reused for the next dispatch.
     */
    @Transactional
    public BoxResponse updateState(String txref, BoxState newState) {
        Box box = getBox(txref);

        if (newState == BoxState.LOADING && !box.hasEnoughBatteryToLoad()) {
            throw new BusinessRuleException(batteryMessage(box.getBatteryCapacity()));
        }
        if (newState == BoxState.IDLE) {
            box.getItems().clear();
        }
        box.setState(newState);
        return BoxResponse.from(boxRepository.save(box));
    }

    private Box getBox(String txref) {
        return boxRepository.findByTxref(txref)
                .orElseThrow(() -> new ResourceNotFoundException("No box found with txref '%s'".formatted(txref)));
    }

    private static String batteryMessage(int battery) {
        return "Battery is at %d%%; at least %d%% is required for loading"
                .formatted(battery, Box.MIN_BATTERY_TO_LOAD);
    }
}
