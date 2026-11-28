package com.example.smartfridge.api;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

class GroceryListNameIntegrationTests extends ApiIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static String rename(String name, long version) {
        return """
                {"name":"%s","description":"weekly","version":%d}
                """.formatted(name, version);
    }

    @Test
    void sameNameIsRejectedWithinAHouseholdIgnoringCaseAndSurroundingSpaces() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        Session member = joinAsMember(owner, "member");
        createGroceryList(owner, "Weekly");

        for (String duplicate : new String[] {"Weekly", "weekly", "  WEEKLY  "}) {
            mockMvc.perform(json(member.as(post(Paths.GROCERY_LISTS)), TestBodies.groceryList(duplicate)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("already has a grocery list named")));
        }
        mockMvc.perform(owner.as(get(Paths.GROCERY_LISTS)))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void differentHouseholdsCanUseTheSameName() throws Exception {
        Session first = register("first");
        createFridge(first, "Home");
        Session second = register("second");
        createFridge(second, "Elsewhere");

        createGroceryList(first, "Weekly");
        createGroceryList(second, "Weekly");

        mockMvc.perform(first.as(get(Paths.GROCERY_LISTS)))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(second.as(get(Paths.GROCERY_LISTS)))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void renamingToATakenNameIsRejectedButKeepingOrRecasingTheOwnNameWorks() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        createGroceryList(owner, "Weekly");
        long partyId = createGroceryList(owner, "Party");

        mockMvc.perform(json(owner.as(put(Paths.groceryList(partyId))), rename("weekly", 0)))
                .andExpect(status().isConflict());
        mockMvc.perform(owner.as(get(Paths.groceryList(partyId))))
                .andExpect(jsonPath("$.name").value("Party"));

        mockMvc.perform(json(owner.as(put(Paths.groceryList(partyId))), rename("PARTY", 0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("PARTY"));
    }

    @Test
    void aNameBecomesAvailableAgainAfterItsListIsDeleted() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long listId = createGroceryList(owner, "Weekly");

        mockMvc.perform(owner.as(delete(Paths.groceryList(listId)))).andExpect(status().isNoContent());

        createGroceryList(owner, "Weekly");
    }

    @Test
    void theDatabaseEnforcesTheRuleEvenIfTheApplicationCheckIsBypassed() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long listId = createGroceryList(owner, "Weekly");

        assertThrows(DuplicateKeyException.class, () -> jdbcTemplate.update("""
                insert into grocery_list (id, name, fridge_id, user_id, version, created_at, updated_at)
                select nextval('grocery_list_seq'), 'WEEKLY', fridge_id, user_id, 0, now(), now()
                from grocery_list where id = ?
                """, listId));
        mockMvc.perform(owner.as(get(Paths.GROCERY_LISTS)))
                .andExpect(jsonPath("$.totalElements").value(1));
    }
}
