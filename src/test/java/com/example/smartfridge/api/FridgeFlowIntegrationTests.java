package com.example.smartfridge.api;

import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end happy paths. These also prove that nothing relies on lazy loading outside a transaction. */
class FridgeFlowIntegrationTests extends ApiIntegrationTest {

    @Test
    void ownerCreatesFridgeAddsItemsAndReadsThemBack() throws Exception {
        Session owner = register("owner");
        long fridgeId = createFridge(owner, "Home");
        long itemId = addItem(owner, "Milk", 2);

        mockMvc.perform(owner.as(get(Paths.FRIDGE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(fridgeId))
                .andExpect(jsonPath("$.name").value("Home"));
        mockMvc.perform(owner.as(get(Paths.item(itemId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Milk"))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.fridgeId").value(fridgeId));
        mockMvc.perform(owner.as(get(Paths.ITEMS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(itemId));
        mockMvc.perform(owner.as(get(Paths.ME)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(owner.username()))
                .andExpect(jsonPath("$.fridgeId").value(fridgeId))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void invitedUserJoinsSeesSharedDataAndCanLeave() throws Exception {
        Session owner = register("owner");
        long fridgeId = createFridge(owner, "Shared");
        long itemId = addItem(owner, "Butter", 1);
        Session member = register("member");
        long inviteId = invite(owner, member);

        mockMvc.perform(member.as(get(Paths.INVITES)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..[?(@.id == %d)].fridgeName".formatted(inviteId)).value("Shared"));
        acceptInvite(member, inviteId);

        mockMvc.perform(member.as(get(Paths.item(itemId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fridgeId").value(fridgeId));
        mockMvc.perform(owner.as(get(Paths.ACTIVITY)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.action == 'USER_JOINED')].username").value(member.username()));

        mockMvc.perform(member.as(post(Paths.LEAVE))).andExpect(status().is2xxSuccessful());
        mockMvc.perform(member.as(get(Paths.item(itemId)))).andExpect(status().isNotFound());
    }

    @Test
    void groceryListItemsCanBeAddedAndListed() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long listId = createGroceryList(owner, "Weekly");
        long groceryItemId = addGroceryItem(owner, listId, "Eggs");

        mockMvc.perform(owner.as(get(Paths.groceryList(listId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Weekly"));
        mockMvc.perform(owner.as(get(Paths.groceryItems(listId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..[?(@.id == %d)].name".formatted(groceryItemId)).value("Eggs"));
        mockMvc.perform(owner.as(get(Paths.GROCERY_LISTS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..[?(@.id == %d)].name".formatted(listId)).value("Weekly"));
    }
}
