package com.example.smartfridge.api;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ErrorHandlingIntegrationTests extends ApiIntegrationTest {

    @Test
    void requestWithoutTokenIsRejectedAsProblemJson() throws Exception {
        mockMvc.perform(get(Paths.FRIDGE))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void requestWithGarbageTokenIsRejected() throws Exception {
        mockMvc.perform(get(Paths.FRIDGE).header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void malformedJsonReturns400NotServerError() throws Exception {
        mockMvc.perform(json(post(Paths.LOGIN), "{\"username\": "))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void validationFailureListsEachInvalidField() throws Exception {
        mockMvc.perform(json(post(Paths.REGISTER), """
                        {"username":"ab","email":"not-an-email","password":"short"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.errors.username").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void wrongPathVariableTypeReturns400() throws Exception {
        Session user = register("typed");
        mockMvc.perform(user.as(get(Paths.ITEMS + "/not-a-number")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unsupportedMethodReturns405() throws Exception {
        Session user = register("method");
        mockMvc.perform(user.as(delete(Paths.ME)))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void unknownRouteReturns404() throws Exception {
        Session user = register("route");
        mockMvc.perform(user.as(get("/api/does-not-exist")))
                .andExpect(status().isNotFound());
    }

    @Test
    void duplicateRegistrationReturns409WithoutLeakingSql() throws Exception {
        Session existing = register("dup");
        mockMvc.perform(json(post(Paths.REGISTER), """
                        {"username":"%s","email":"other-%s@example.com","password":"%s"}
                        """.formatted(existing.username(), existing.username(), PASSWORD)))
                .andExpect(status().isConflict())
                .andExpect(content().string(not(containsString("constraint"))))
                .andExpect(content().string(not(containsString("insert into"))));
    }

    @Test
    void wrongPasswordAndUnknownUserAreIndistinguishable() throws Exception {
        Session existing = register("login");
        String wrongPassword = mockMvc.perform(json(post(Paths.LOGIN), """
                        {"username":"%s","password":"definitely-wrong"}
                        """.formatted(existing.username())))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        mockMvc.perform(json(post(Paths.LOGIN), """
                        {"username":"%s","password":"definitely-wrong"}
                        """.formatted(uniqueName("ghost"))))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(wrongPassword));
    }

    @Test
    void activityOffsetBeyondLimitReturns400() throws Exception {
        Session user = register("offset");
        mockMvc.perform(json(user.as(post(Paths.FRIDGE)), "Home")).andExpect(status().isCreated());
        mockMvc.perform(user.as(get(Paths.ACTIVITY).param("page", "101").param("size", "100")))
                .andExpect(status().isBadRequest());
    }
}
