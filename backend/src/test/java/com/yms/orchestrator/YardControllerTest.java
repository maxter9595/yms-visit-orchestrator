package com.yms.orchestrator;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class YardControllerTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void yardReturnsGenplanConfig() throws Exception {
        mockMvc.perform(get("/api/yard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gateEntry.x").isNumber())
                .andExpect(jsonPath("$.gateExit.y").isNumber())
                .andExpect(jsonPath("$.yardZone.width").isNumber())
                .andExpect(jsonPath("$.docks").isArray())
                .andExpect(jsonPath("$.docks.length()").value(4))
                .andExpect(jsonPath("$.docks[0].name").value("Dock 1"));
    }
}
