package com.example.smartfridge.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;

class AuthIntegrationTests extends ApiIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static String refreshBody(String refreshToken) {
        return "{\"refreshToken\":\"" + refreshToken + "\"}";
    }

    private MvcResult login(String username, String password) throws Exception {
        return mockMvc.perform(json(post(Paths.LOGIN), """
                {"username":"%s","password":"%s"}
                """.formatted(username, password)))
                .andReturn();
    }

    private void expectAccess(String accessToken, int expectedStatus) throws Exception {
        mockMvc.perform(get(Paths.ME).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().is(expectedStatus));
    }

    @Test
    void registrationAndLoginReturnAShortLivedAccessTokenAndARefreshTokenButNeverThePassword() throws Exception {
        Session user = register("auth");

        MvcResult login = login(user.username(), PASSWORD);

        assertEquals(200, login.getResponse().getStatus());
        assertEquals(900, ((Number) read(login, "$.expiresIn")).intValue());
        String body = login.getResponse().getContentAsString();
        mockMvc.perform(get(Paths.ME).header(HttpHeaders.AUTHORIZATION, "Bearer " + read(login, "$.accessToken")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(user.username()))
                .andExpect(content().string(not(containsString("password"))));
        assertEquals(false, body.contains("password"));
        assertEquals(false, user.registrationBody().contains("password"));
        assertEquals(
                1,
                jdbcTemplate.queryForObject(
                        "select count(*) from app_user where username = ? and password like '$2%'",
                        Integer.class, user.username()));
    }

    @Test
    void refreshTokenIsStoredOnlyAsAHash() throws Exception {
        Session user = register("hash");
        String refreshToken = read(login(user.username(), PASSWORD), "$.refreshToken");

        assertEquals(
                0,
                jdbcTemplate.queryForObject(
                        "select count(*) from refresh_token where token_hash = ?", Integer.class, refreshToken));
    }

    @Test
    void refreshRotatesTheTokenAndTheOldOneStopsWorking() throws Exception {
        Session user = register("rotate");
        String firstRefresh = read(login(user.username(), PASSWORD), "$.refreshToken");

        MvcResult refreshed = mockMvc.perform(json(post(Paths.REFRESH), refreshBody(firstRefresh)))
                .andExpect(status().isOk())
                .andReturn();
        String secondRefresh = read(refreshed, "$.refreshToken");

        assertNotEquals(firstRefresh, secondRefresh);
        expectAccess(read(refreshed, "$.accessToken"), 200);
        mockMvc.perform(json(post(Paths.REFRESH), refreshBody(firstRefresh))).andExpect(status().isUnauthorized());
    }

    @Test
    void reusingAnAlreadyRotatedRefreshTokenEndsEverySessionOfThatUser() throws Exception {
        Session user = register("reuse");
        String stolen = read(login(user.username(), PASSWORD), "$.refreshToken");
        String legitimate = read(
                mockMvc.perform(json(post(Paths.REFRESH), refreshBody(stolen)))
                        .andExpect(status().isOk())
                        .andReturn(),
                "$.refreshToken");

        mockMvc.perform(json(post(Paths.REFRESH), refreshBody(stolen))).andExpect(status().isUnauthorized());

        mockMvc.perform(json(post(Paths.REFRESH), refreshBody(legitimate))).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesTheRefreshToken() throws Exception {
        Session user = register("logout");
        String refreshToken = read(login(user.username(), PASSWORD), "$.refreshToken");

        mockMvc.perform(json(post(Paths.LOGOUT), refreshBody(refreshToken))).andExpect(status().isNoContent());

        mockMvc.perform(json(post(Paths.REFRESH), refreshBody(refreshToken))).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownOrExpiredRefreshTokenIsRejected() throws Exception {
        Session user = register("expired");
        String refreshToken = read(login(user.username(), PASSWORD), "$.refreshToken");
        jdbcTemplate.update("""
                update refresh_token set expires_at = now() - interval '1 minute'
                where user_id = (select user_id from app_user where username = ?)
                """, user.username());

        mockMvc.perform(json(post(Paths.REFRESH), refreshBody(refreshToken))).andExpect(status().isUnauthorized());
        mockMvc.perform(json(post(Paths.REFRESH), refreshBody("never-issued"))).andExpect(status().isUnauthorized());
        mockMvc.perform(json(post(Paths.REFRESH), "{}")).andExpect(status().isBadRequest());
    }

    @Test
    void changingThePasswordInvalidatesExistingAccessAndRefreshTokens() throws Exception {
        Session user = register("password");
        MvcResult oldLogin = login(user.username(), PASSWORD);
        String oldAccess = read(oldLogin, "$.accessToken");
        String oldRefresh = read(oldLogin, "$.refreshToken");
        String newPassword = "a-brand-new-password";

        mockMvc.perform(json(
                        put(Paths.PASSWORD).header(HttpHeaders.AUTHORIZATION, "Bearer " + oldAccess),
                        """
                        {"oldPassword":"%s","newPassword":"%s"}
                        """.formatted(PASSWORD, newPassword)))
                .andExpect(status().isNoContent());

        expectAccess(oldAccess, 401);
        expectAccess(user.token(), 401);
        mockMvc.perform(json(post(Paths.REFRESH), refreshBody(oldRefresh))).andExpect(status().isUnauthorized());
        assertEquals(401, login(user.username(), PASSWORD).getResponse().getStatus());
        expectAccess(read(login(user.username(), newPassword), "$.accessToken"), 200);
    }

    @Test
    void wrongOldPasswordDoesNotChangeAnything() throws Exception {
        Session user = register("wrong");

        mockMvc.perform(json(user.as(put(Paths.PASSWORD)), """
                        {"oldPassword":"not-my-password","newPassword":"a-brand-new-password"}
                        """)).andExpect(status().isBadRequest());

        expectAccess(user.token(), 200);
        assertEquals(200, login(user.username(), PASSWORD).getResponse().getStatus());
    }

    @Test
    void disabledAccountCanNeitherLogInNorUseItsTokens() throws Exception {
        Session user = register("disabled");
        String refreshToken = read(login(user.username(), PASSWORD), "$.refreshToken");
        jdbcTemplate.update("update app_user set enabled = false where username = ?", user.username());

        expectAccess(user.token(), 401);
        assertEquals(401, login(user.username(), PASSWORD).getResponse().getStatus());
        mockMvc.perform(json(post(Paths.REFRESH), refreshBody(refreshToken))).andExpect(status().isUnauthorized());
    }
}
