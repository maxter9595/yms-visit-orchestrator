package com.yms.orchestrator;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "yms.rate-limit.enabled=true",
        "yms.rate-limit.capacity=2",
        "yms.rate-limit.refill-tokens=2",
        "yms.rate-limit.refill-duration-seconds=60"
})
@AutoConfigureMockMvc
class RateLimitTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    @WithMockUser(username = "rate-limit-user", roles = "VIEWER")
    void exceedingRateLimitReturns429() throws Exception {
        mockMvc.perform(get("/api/visits")).andExpect(status().isOk());
        mockMvc.perform(get("/api/visits")).andExpect(status().isOk());
        mockMvc.perform(get("/api/visits"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(header().exists("X-RateLimit-Remaining"));
    }
}
