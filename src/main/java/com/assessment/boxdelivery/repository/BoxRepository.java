package com.assessment.boxdelivery.repository;

import com.assessment.boxdelivery.model.Box;
import com.assessment.boxdelivery.model.BoxState;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BoxRepository extends JpaRepository<Box, Long> {

    Optional<Box> findByTxref(String txref);

    boolean existsByTxref(String txref);

    List<Box> findByStateInAndBatteryCapacityGreaterThanEqual(List<BoxState> states, int minBattery);
}
