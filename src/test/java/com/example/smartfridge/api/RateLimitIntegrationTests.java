package com.example.smartfridge.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/** Runs in its own application context with a low limit, so it cannot disturb the other tests. */
@TestPropertySource(properties = "app.security.rate-limit.max-attempts=4")
class RateLimitIntegrationTests extends ApiIntegrationTest {

    private static String login(String username, String password) {
        return """
                {"username":"%s","password":"%s"}
                """.formatted(username, password);
    }

    @Test
    void repeatedLoginAttemptsFromOneAddressAreCutOffEvenWithTheRightPassword() throws Exception {
        Session user = register("limited");
        for (int attempt = 0; attempt < 4; attempt++) {
            mockMvc.perform(json(
                            post(Paths.LOGIN).with(request -> {
                                request.setRemoteAddr("203.0.113.7");
                                return request;
                            }),
                            login(uniqueName("guess"), "wrong-password")))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(json(
                        post(Paths.LOGIN).with(request -> {
                            request.setRemoteAddr("203.0.113.7");
                            return request;
                        }),
                        login(user.username(), PASSWORD)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status").value(429));
        // Another client address is not affected.
        mockMvc.perform(json(
                        post(Paths.LOGIN).with(request -> {
                            request.setRemoteAddr("203.0.113.8");
                            return request;
                        }),
                        login(user.username(), PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void guessingOneAccountFromManyAddressesIsCutOffToo() throws Exception {
        Session user = register("targeted");
        for (int attempt = 0; attempt < 4; attempt++) {
            String address = "198.51.100." + (attempt + 1);
            mockMvc.perform(json(
                            post(Paths.LOGIN).with(request -> {
                                request.setRemoteAddr(address);
                                return request;
                            }),
                            login(user.username(), "wrong-password")))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(json(
                        post(Paths.LOGIN).with(request -> {
                            request.setRemoteAddr("198.51.100.99");
                            return request;
                        }),
                        login(user.username(), PASSWORD)))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void registrationIsRateLimitedPerAddress() throws Exception {
        for (int attempt = 0; attempt < 4; attempt++) {
            String name = uniqueName("spam");
            mockMvc.perform(json(
                            post(Paths.REGISTER).with(request -> {
                                request.setRemoteAddr("192.0.2.44");
                                return request;
                            }),
                            """
                    {"username":"%s","email":"%s@example.com","password":"%s"}
                    """.formatted(name, name, PASSWORD)))
                    .andExpect(status().isCreated());
        }

        String name = uniqueName("spam");
        mockMvc.perform(json(
                        post(Paths.REGISTER).with(request -> {
                            request.setRemoteAddr("192.0.2.44");
                            return request;
                        }),
                        """
                {"username":"%s","email":"%s@example.com","password":"%s"}
                """.formatted(name, name, PASSWORD)))
                .andExpect(status().isTooManyRequests());
    }
}
