package com.example.smartfridge.api;

import com.example.smartfridge.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base for tests that drive the real HTTP layer, security filter chain and PostgreSQL schema.
 * Every test registers its own uniquely named users, so tests do not depend on each other or on order.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class ApiIntegrationTest {

    protected static final String PASSWORD = "correct-horse-battery";

    @Autowired
    protected MockMvc mockMvc;

    protected static String uniqueName(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    /** Registers a new user and returns the session that authenticates as them. */
    protected Session register(String prefix) throws Exception {
        String username = uniqueName(prefix);
        MvcResult result = mockMvc.perform(post(Paths.REGISTER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","email":"%s@example.com","password":"%s"}
                                """.formatted(username, username, PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn();
        String body = result.getResponse().getContentAsString();
        return new Session(username, JsonPath.read(body, Paths.TOKEN_JSON_PATH), body);
    }

    protected static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    protected static <T> T read(MvcResult result, String jsonPath) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), jsonPath);
    }

    protected static long readLong(MvcResult result, String jsonPath) throws Exception {
        return ((Number) read(result, jsonPath)).longValue();
    }

    public record Session(String username, String token, String registrationBody) {
        public MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder builder) {
            return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
    }
}
