package com.yms.orchestrator;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class IdempotencyTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    @WithMockUser(roles = "OPERATOR")
    void sameIdempotencyKeyDoesNotCreateDuplicateVisit() throws Exception {
        String body = "{\"vehicleId\":\"TRUCK-IDEM-1\",\"driverName\":\"Ivan\",\"slotId\":null}";

        mockMvc.perform(post("/api/visits")
                        .header("Idempotency-Key", "idem-key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/visits")
                        .header("Idempotency-Key", "idem-key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());

        long count = visitRepository.findAll().stream()
                .filter(v -> "TRUCK-IDEM-1".equals(v.getVehicleId()))
                .count();
        assertThat(count).as("visit must not be duplicated").isEqualTo(1);
    }

    @Test
    @WithMockUser(roles = "OPERATOR")
    void missingIdempotencyKeyReturns400() throws Exception {
        mockMvc.perform(post("/api/visits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleId\":\"TRUCK-1\",\"driverName\":\"Ivan\"}"))
                .andExpect(status().isBadRequest());
    }
}
