package com.assessment.boxdelivery.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "boxes")
@Getter
@Setter
@NoArgsConstructor
public class Box {

    public static final int MIN_BATTERY_TO_LOAD = 25;

    public static final int MAX_WEIGHT_LIMIT = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String txref;

    @Column(name = "weight_limit", nullable = false)
    private int weightLimit;

    @Column(name = "battery_capacity", nullable = false)
    private int batteryCapacity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BoxState state = BoxState.IDLE;

    @OneToMany(mappedBy = "box", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Item> items = new ArrayList<>();

    public Box(String txref, int weightLimit, int batteryCapacity, BoxState state) {
        this.txref = txref;
        this.weightLimit = weightLimit;
        this.batteryCapacity = batteryCapacity;
        this.state = state;
    }

    public int loadedWeight() {
        return items.stream().mapToInt(Item::getWeight).sum();
    }

    public int remainingCapacity() {
        return weightLimit - loadedWeight();
    }

    public boolean hasEnoughBatteryToLoad() {
        return batteryCapacity >= MIN_BATTERY_TO_LOAD;
    }

    public boolean isAvailableForLoading() {
        return (state == BoxState.IDLE || state == BoxState.LOADING)
                && hasEnoughBatteryToLoad()
                && remainingCapacity() > 0;
    }

    public void addItem(Item item) {
        items.add(item);
        item.setBox(this);
    }
}
