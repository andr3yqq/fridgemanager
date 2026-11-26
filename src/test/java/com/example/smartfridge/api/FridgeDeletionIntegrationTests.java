package com.example.smartfridge.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class FridgeDeletionIntegrationTests extends ApiIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private int count(String sql, Object... args) {
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, args);
        return count == null ? 0 : count;
    }

    private int historyCommits(long fridgeId) {
        return count(
                "select count(*) from jv_commit_property where property_name = 'fridgeId' " + "and property_value = ?",
                String.valueOf(fridgeId));
    }

    @Test
    void deletingAFridgeRemovesAllOfItsDataIncludingChangeHistoryAndFreesItsMembers() throws Exception {
        String marker = uniqueName("doomed");
        Session owner = register("owner");
        long fridgeId = createFridge(owner, "Doomed fridge");
        Session member = joinAsMember(owner, "member");
        long itemId = addItem(owner, marker + "-item", 2);
        mockMvc.perform(json(owner.as(post(Paths.restock(itemId))), "{\"amount\":1}"))
                .andExpect(status().isOk());
        long listId = createGroceryList(member, marker + "-list");
        addGroceryItem(member, listId, marker + "-grocery");
        invite(owner, register("pending"));

        Session survivor = register("survivor");
        long survivorFridgeId = createFridge(survivor, "Surviving fridge");
        long survivorItemId = addItem(survivor, "survivor-item", 1);
        int survivorCommits = historyCommits(survivorFridgeId);
        assertThat(historyCommits(fridgeId)).isGreaterThanOrEqualTo(4);
        assertThat(survivorCommits).isPositive();

        mockMvc.perform(owner.as(delete(Paths.FRIDGE))).andExpect(status().isNoContent());

        assertEquals(0, count("select count(*) from fridges where fridge_id = ?", fridgeId));
        assertEquals(0, count("select count(*) from item_record where fridge_id = ?", fridgeId));
        assertEquals(0, count("select count(*) from grocery_list where fridge_id = ?", fridgeId));
        assertEquals(0, count("select count(*) from grocery_item where grocery_list_id = ?", listId));
        assertEquals(0, count("select count(*) from fridge_user_log where fridge_id = ?", fridgeId));
        assertEquals(0, count("select count(*) from fridge_invites where fridge_id = ?", fridgeId));
        assertEquals(0, historyCommits(fridgeId));
        assertEquals(0, count("select count(*) from jv_snapshot where state like ?", "%" + marker + "%"));
        assertEquals(
                0, count("select count(*) from jv_commit_property where property_value like ?", "%" + marker + "%"));

        // Members keep their accounts and can start over.
        mockMvc.perform(member.as(get(Paths.ME)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fridgeId").doesNotExist());
        mockMvc.perform(member.as(get(Paths.FRIDGE))).andExpect(status().isNotFound());
        createFridge(member, "Fresh start");

        // Another household is untouched.
        assertEquals(survivorCommits, historyCommits(survivorFridgeId));
        mockMvc.perform(survivor.as(get(Paths.item(survivorItemId)))).andExpect(status().isOk());
        mockMvc.perform(survivor.as(get(Paths.itemHistory(survivorItemId)))).andExpect(status().isOk());
    }
}
