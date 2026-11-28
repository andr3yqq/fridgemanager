package com.example.smartfridge.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class OwnershipTransferIntegrationTests extends ApiIntegrationTest {

    private long userId(Session session) throws Exception {
        return readLong(mockMvc.perform(session.as(get(Paths.ME))).andReturn(), "$.id");
    }

    private static String newOwner(long userId) {
        return "{\"newOwnerId\":" + userId + "}";
    }

    @Test
    void membersAreListedWithTheOwnerMarkedAndWithoutEmailAddresses() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        Session member = joinAsMember(owner, "member");

        mockMvc.perform(member.as(get(Paths.MEMBERS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[?(@.username == '%s')].owner".formatted(owner.username()))
                        .value(true))
                .andExpect(jsonPath("$.content[?(@.username == '%s')].owner".formatted(member.username()))
                        .value(false))
                .andExpect(jsonPath("$.content[0].email").doesNotExist())
                .andExpect(jsonPath("$.content[0].password").doesNotExist());
        mockMvc.perform(register("outsider").as(get(Paths.MEMBERS))).andExpect(status().isNotFound());
    }

    @Test
    void ownerHandsTheFridgeOverThenLeavesAsAMember() throws Exception {
        Session owner = register("owner");
        long fridgeId = createFridge(owner, "Home");
        long itemId = addItem(owner, "Milk", 1);
        Session member = joinAsMember(owner, "member");
        long memberId = userId(member);

        mockMvc.perform(owner.as(Paths.leave())).andExpect(status().isForbidden());

        mockMvc.perform(json(owner.as(put(Paths.OWNER)), newOwner(memberId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(fridgeId))
                .andExpect(jsonPath("$.ownerId").value(memberId));

        // The previous owner is now an ordinary member: still inside, but without owner rights.
        mockMvc.perform(owner.as(get(Paths.item(itemId)))).andExpect(status().isOk());
        mockMvc.perform(owner.as(delete(Paths.FRIDGE))).andExpect(status().isForbidden());
        mockMvc.perform(owner.as(Paths.invite(register("friend").username()))).andExpect(status().isForbidden());
        mockMvc.perform(json(owner.as(put(Paths.OWNER)), newOwner(userId(owner))))
                .andExpect(status().isForbidden());

        // The new owner has them.
        long version = readLong(mockMvc.perform(member.as(get(Paths.FRIDGE))).andReturn(), "$.version");
        mockMvc.perform(json(member.as(patch(Paths.FRIDGE)), """
                        {"name":"Renamed","version":%d}
                        """.formatted(version)))
                .andExpect(status().isOk());
        invite(member, register("guest"));
        mockMvc.perform(member.as(Paths.leave())).andExpect(status().isForbidden());

        // And the previous owner can leave; the fridge and its data stay.
        mockMvc.perform(owner.as(Paths.leave())).andExpect(status().isNoContent());
        mockMvc.perform(owner.as(get(Paths.FRIDGE))).andExpect(status().isNotFound());
        mockMvc.perform(member.as(get(Paths.item(itemId)))).andExpect(status().isOk());
        mockMvc.perform(member.as(get(Paths.MEMBERS)))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(member.as(get(Paths.ACTIVITY)))
                .andExpect(jsonPath("$.content[?(@.action == 'OWNERSHIP_TRANSFERRED')].details.newOwner")
                        .value(member.username()));
    }

    @Test
    void onlyTheOwnerCanTransferAndOnlyToAMemberOfTheSameFridge() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long ownerId = userId(owner);
        Session member = joinAsMember(owner, "member");
        Session otherOwner = register("other");
        createFridge(otherOwner, "Elsewhere");
        Session loner = register("loner");

        mockMvc.perform(json(member.as(put(Paths.OWNER)), newOwner(userId(member))))
                .andExpect(status().isForbidden());
        mockMvc.perform(json(owner.as(put(Paths.OWNER)), newOwner(userId(otherOwner))))
                .andExpect(status().isNotFound());
        mockMvc.perform(json(owner.as(put(Paths.OWNER)), newOwner(userId(loner))))
                .andExpect(status().isNotFound());
        mockMvc.perform(json(owner.as(put(Paths.OWNER)), newOwner(999_999_999L)))
                .andExpect(status().isNotFound());
        mockMvc.perform(json(owner.as(put(Paths.OWNER)), newOwner(ownerId))).andExpect(status().isBadRequest());
        mockMvc.perform(json(owner.as(put(Paths.OWNER)), "{}")).andExpect(status().isBadRequest());
        // Someone from another household cannot take a fridge over either.
        mockMvc.perform(json(otherOwner.as(put(Paths.OWNER)), newOwner(userId(member))))
                .andExpect(status().isNotFound());

        mockMvc.perform(owner.as(get(Paths.FRIDGE)))
                .andExpect(jsonPath("$.ownerId").value(ownerId));
        mockMvc.perform(otherOwner.as(get(Paths.FRIDGE)))
                .andExpect(jsonPath("$.ownerId").value(userId(otherOwner)));
    }
}
