package com.example.smartfridge.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InviteIntegrationTests extends ApiIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void onlyTheOwnerCanInvite() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        Session member = joinAsMember(owner, "member");
        Session outsider = register("outsider");

        mockMvc.perform(member.as(Paths.invite(outsider.username()))).andExpect(status().isForbidden());

        mockMvc.perform(outsider.as(get(Paths.INVITES)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void inviteWorksOnceAndIsNoLongerListedAfterAcceptance() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        Session invited = register("invited");
        long inviteId = invite(owner, invited);

        acceptInvite(invited, inviteId);

        mockMvc.perform(invited.as(get(Paths.INVITES))).andExpect(jsonPath("$.content.length()").value(0));
        mockMvc.perform(invited.as(post(Paths.LEAVE))).andExpect(status().is2xxSuccessful());
        mockMvc.perform(invited.as(Paths.acceptInvite(inviteId))).andExpect(status().isConflict());
        assertEquals("ACCEPTED", jdbcTemplate.queryForObject(
                "select status from fridge_invites where id = ?", String.class, inviteId));
    }

    @Test
    void secondPendingInviteForTheSamePersonIsRejectedButReinvitingAfterTheyLeftWorks() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        Session invited = register("invited");
        long firstInvite = invite(owner, invited);

        mockMvc.perform(owner.as(Paths.invite(invited.username()))).andExpect(status().isConflict());

        acceptInvite(invited, firstInvite);
        mockMvc.perform(invited.as(post(Paths.LEAVE))).andExpect(status().is2xxSuccessful());
        acceptInvite(invited, invite(owner, invited));
        mockMvc.perform(invited.as(get(Paths.FRIDGE))).andExpect(status().isOk());
    }

    @Test
    void expiredInviteIsNotListedCannotBeAcceptedAndCanBeReissued() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        Session invited = register("invited");
        long inviteId = invite(owner, invited);
        jdbcTemplate.update("update fridge_invites set expires_at = now() - interval '1 minute' where id = ?",
                inviteId);

        mockMvc.perform(invited.as(get(Paths.INVITES))).andExpect(jsonPath("$.content.length()").value(0));
        mockMvc.perform(invited.as(Paths.acceptInvite(inviteId))).andExpect(status().isConflict());
        mockMvc.perform(invited.as(get(Paths.FRIDGE))).andExpect(status().isNotFound());

        long reissued = invite(owner, invited);
        acceptInvite(invited, reissued);
        mockMvc.perform(invited.as(get(Paths.FRIDGE))).andExpect(status().isOk());
    }

    @Test
    void newInviteExpiresInSevenDays() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        Session invited = register("invited");
        long inviteId = invite(owner, invited);

        Long days = jdbcTemplate.queryForObject(
                "select extract(day from (expires_at - created_at))::bigint from fridge_invites where id = ?",
                Long.class, inviteId);
        assertEquals(7L, days);
    }
}
