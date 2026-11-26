package com.example.smartfridge.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

class FridgeSettingsIntegrationTests extends ApiIntegrationTest {

    @Test
    void newFridgeDefaultsToVilniusTime() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");

        mockMvc.perform(owner.as(get(Paths.FRIDGE)))
                .andExpect(jsonPath("$.timeZone").value("Europe/Vilnius"));
    }

    @Test
    void ownerCanChooseTheTimeZoneWhenCreatingTheFridge() throws Exception {
        Session owner = register("owner");

        mockMvc.perform(json(owner.as(post(Paths.FRIDGE)), """
                        {"name":"Flat","timeZone":"America/New_York"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.timeZone").value("America/New_York"));
    }

    @Test
    void unknownTimeZoneIsRejected() throws Exception {
        Session owner = register("owner");

        mockMvc.perform(json(owner.as(post(Paths.FRIDGE)), """
                        {"name":"Flat","timeZone":"Mars/Olympus_Mons"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.timeZone").exists());
        mockMvc.perform(owner.as(get(Paths.FRIDGE))).andExpect(status().isNotFound());
    }

    @Test
    void ownerCanChangeTimeZoneAndNameLater() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long version = readLong(mockMvc.perform(owner.as(get(Paths.FRIDGE))).andReturn(), "$.version");

        MvcResult updated = mockMvc.perform(json(owner.as(patch(Paths.FRIDGE)), """
                        {"timeZone":"Asia/Tokyo","version":%d}
                        """.formatted(version)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timeZone").value("Asia/Tokyo"))
                .andExpect(jsonPath("$.name").value("Home"))
                .andReturn();
        mockMvc.perform(json(owner.as(patch(Paths.FRIDGE)), """
                        {"name":"  Tokyo flat ","version":%d}
                        """.formatted(readLong(updated, "$.version"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Tokyo flat"))
                .andExpect(jsonPath("$.timeZone").value("Asia/Tokyo"));
    }

    @Test
    void memberCannotChangeFridgeSettings() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        Session member = joinAsMember(owner, "member");
        long version = readLong(mockMvc.perform(owner.as(get(Paths.FRIDGE))).andReturn(), "$.version");

        mockMvc.perform(json(member.as(patch(Paths.FRIDGE)), """
                        {"timeZone":"Asia/Tokyo","version":%d}
                        """.formatted(version)))
                .andExpect(status().isForbidden());
        mockMvc.perform(owner.as(get(Paths.FRIDGE)))
                .andExpect(jsonPath("$.timeZone").value("Europe/Vilnius"));
    }

    @Test
    void settingsUpdateNeedsTheCurrentVersionAndAValidZone() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long version = readLong(mockMvc.perform(owner.as(get(Paths.FRIDGE))).andReturn(), "$.version");

        mockMvc.perform(json(owner.as(patch(Paths.FRIDGE)), """
                        {"timeZone":"Asia/Tokyo","version":%d}
                        """.formatted(version + 7)))
                .andExpect(status().isConflict());
        mockMvc.perform(json(owner.as(patch(Paths.FRIDGE)), "{\"timeZone\":\"Asia/Tokyo\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(json(owner.as(patch(Paths.FRIDGE)), """
                        {"timeZone":"Nowhere/Land","version":%d}
                        """.formatted(version)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(json(owner.as(patch(Paths.FRIDGE)), """
                        {"name":"   ","version":%d}
                        """.formatted(version)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(owner.as(get(Paths.FRIDGE)))
                .andExpect(jsonPath("$.timeZone").value("Europe/Vilnius"))
                .andExpect(jsonPath("$.name").value("Home"));
    }

    @Test
    void purchaseDateInTheFutureIsRejectedAndExpiryStatusIsReported() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");

        mockMvc.perform(json(owner.as(post(Paths.ITEMS)), """
                        {"name":"Milk","quantity":1,"buyingDate":"2999-01-01","expirationDate":"2999-02-01"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.buyingDate").exists());
        mockMvc.perform(json(owner.as(post(Paths.ITEMS)), """
                        {"name":"Old milk","quantity":1,"buyingDate":"2000-01-01","expirationDate":"2000-01-05"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.expiryStatus").value("EXPIRED"));
        mockMvc.perform(json(owner.as(post(Paths.ITEMS)), """
                        {"name":"Canned beans","quantity":1,"expirationDate":"2999-01-01"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.expiryStatus").value("FRESH"));
        mockMvc.perform(json(owner.as(post(Paths.ITEMS)), "{\"name\":\"Salt\",\"quantity\":1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.expiryStatus").doesNotExist());
    }
}
