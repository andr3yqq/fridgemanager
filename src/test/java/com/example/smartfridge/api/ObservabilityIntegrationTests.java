package com.example.smartfridge.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;

class ObservabilityIntegrationTests extends ApiIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void healthAndProbesArePublicAndShowNoDetails() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
        mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mockMvc.perform(get("/actuator/info")).andExpect(status().isOk());
    }

    @Test
    void metricsAndOtherManagementEndpointsAreNotPublic() throws Exception {
        Session user = register("plain");

        for (String endpoint : new String[] {
            "/actuator/prometheus",
            "/actuator/env",
            "/actuator/beans",
            "/actuator/heapdump",
            "/actuator/metrics",
            "/actuator"
        }) {
            mockMvc.perform(get(endpoint)).andExpect(status().isUnauthorized());
            mockMvc.perform(user.as(get(endpoint))).andExpect(status().isForbidden());
        }
    }

    @Test
    void adminCanScrapeMetricsButSensitiveEndpointsStayUnexposed() throws Exception {
        Session admin = register("admin");
        jdbcTemplate.update("update app_user set role = 'ADMIN' where username = ?", admin.username());

        mockMvc.perform(admin.as(get("/actuator/prometheus")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("jvm_memory_used_bytes")))
                .andExpect(content().string(containsString("http_server_requests")));
        mockMvc.perform(admin.as(get("/actuator/env"))).andExpect(status().isNotFound());
        mockMvc.perform(admin.as(get("/actuator/heapdump"))).andExpect(status().isNotFound());
    }

    @Test
    void everyResponseCarriesACorrelationId() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(header().string("X-Request-Id", matchesPattern("[0-9a-f-]{36}")));
        mockMvc.perform(get("/actuator/health").header("X-Request-Id", "trace-abc.123"))
                .andExpect(header().string("X-Request-Id", "trace-abc.123"));
        // An ID that could forge log lines is replaced rather than echoed.
        mockMvc.perform(get(Paths.FRIDGE).header("X-Request-Id", "evil\\nINFO forged"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("X-Request-Id", not(containsString("forged"))));
    }

    @Test
    void oversizedRequestBodyIsRejected() throws Exception {
        String hugeName = "x".repeat(300 * 1024);

        MvcResult result = mockMvc.perform(post(Paths.REGISTER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + hugeName + "\"}"))
                .andExpect(status().isContentTooLarge())
                .andReturn();

        assertEquals(413, ((Number) read(result, "$.status")).intValue());
    }
}
