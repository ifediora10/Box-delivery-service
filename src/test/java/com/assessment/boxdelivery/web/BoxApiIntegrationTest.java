package com.assessment.boxdelivery.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end checks over the real HTTP layer and the preloaded H2 data.
 * Each test uses its own txref so the tests stay independent of one another.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BoxApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private String createBoxJson(String txref, int weightLimit, int battery) {
        return """
                {"txref":"%s","weightLimit":%d,"batteryCapacity":%d}
                """.formatted(txref, weightLimit, battery);
    }

    @Test
    @DisplayName("preloaded boxes are available for loading, minus the low-battery and full ones")
    void availableBoxesReflectTheSeededFleet() throws Exception {
        mockMvc.perform(get("/api/v1/boxes/available"))
                .andExpect(status().isOk())
                // idle with room and healthy battery
                .andExpect(jsonPath("$[?(@.txref=='BOX-0001')]").exists())
                // partially loaded, still has room
                .andExpect(jsonPath("$[?(@.txref=='BOX-0003')]").exists())
                // loaded to its exact weight limit
                .andExpect(jsonPath("$[?(@.txref=='BOX-0004')]").doesNotExist())
                // battery at 20%
                .andExpect(jsonPath("$[?(@.txref=='BOX-0006')]").doesNotExist())
                // already out on delivery
                .andExpect(jsonPath("$[?(@.txref=='BOX-0008')]").doesNotExist());
    }

    @Test
    @DisplayName("a box can be created, loaded, and its items read back")
    void createLoadAndReadItems() throws Exception {
        mockMvc.perform(post("/api/v1/boxes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBoxJson("IT-CREATE-1", 400, 90)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.state").value("IDLE"))
                .andExpect(jsonPath("$.remainingCapacity").value(400));

        mockMvc.perform(post("/api/v1/boxes/IT-CREATE-1/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items":[{"name":"Test_Item","weight":250,"code":"TEST_01"}]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/v1/boxes/IT-CREATE-1/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("TEST_01"));

        mockMvc.perform(get("/api/v1/boxes/IT-CREATE-1/battery"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.batteryPercentage").value(90));
    }

    @Test
    @DisplayName("loading past the weight limit returns 409")
    void overweightLoadIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/boxes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBoxJson("IT-HEAVY-1", 200, 90)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/boxes/IT-HEAVY-1/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items":[{"name":"Too_Heavy","weight":300,"code":"HEAVY_1"}]}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("exceeds")));
    }

    @Test
    @DisplayName("loading a box below 25% battery returns 409")
    void lowBatteryLoadIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/boxes/BOX-0007/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items":[{"name":"Anything","weight":10,"code":"ANY_1"}]}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("25%")));
    }

    @Test
    @DisplayName("an item name with illegal characters returns 400 with field details")
    void invalidItemNameIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/boxes/BOX-0001/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items":[{"name":"bad name!","weight":10,"code":"lowercase"}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").exists());
    }

    @Test
    @DisplayName("a weight limit above 500g is rejected")
    void weightLimitAboveMaximumIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/boxes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBoxJson("IT-BIG-1", 900, 90)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.weightLimit").exists());
    }

    @Test
    @DisplayName("an unknown txref returns 404")
    void unknownBoxReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/boxes/DOES-NOT-EXIST/battery"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
