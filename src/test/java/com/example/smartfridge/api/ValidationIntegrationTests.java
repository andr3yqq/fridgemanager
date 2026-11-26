package com.example.smartfridge.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ValidationIntegrationTests extends ApiIntegrationTest {

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "{\"name\":\"Milk\",\"quantity\":-1} | quantity",
                "{\"name\":\"Milk\",\"quantity\":0} | quantity",
                "{\"name\":\"Milk\"} | quantity",
                "{\"name\":\"   \",\"quantity\":1} | name",
                "{\"quantity\":1} | name",
                "{\"name\":\"Milk\",\"quantity\":1,\"price\":-0.01} | price",
                "{\"name\":\"Milk\",\"quantity\":1,\"price\":1.999} | price",
                "{\"name\":\"Milk\",\"quantity\":1,\"buyingDate\":\"2030-01-10\",\"expirationDate\":\"2030-01-09\"} "
                        + "| expirationDateValid",
            })
    void invalidItemIsRejectedWithTheOffendingField(String body, String field) throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");

        mockMvc.perform(json(owner.as(post(Paths.ITEMS)), body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + field).exists());
        mockMvc.perform(owner.as(get(Paths.ITEMS)))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void overlongNameIsRejected() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");

        mockMvc.perform(json(owner.as(post(Paths.ITEMS)), TestBodies.item("x".repeat(101), 1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    void updateAppliesTheSameRulesAsCreate() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long itemId = addItem(owner, "Milk", 2);

        mockMvc.perform(json(owner.as(put(Paths.item(itemId))), TestBodies.item("Milk", -5)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(owner.as(get(Paths.item(itemId))))
                .andExpect(jsonPath("$.quantity").value(2));
    }

    @Test
    void namesAreTrimmedAndPriceKeepsItsExactDecimalValue() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");

        long itemId = readLong(
                mockMvc.perform(json(owner.as(post(Paths.ITEMS)), """
                        {"name":"   Oat milk  ","quantity":1,"category":" Dairy ","price":0.10}
                        """))
                        .andExpect(status().isCreated())
                        .andReturn(),
                "$.id");

        mockMvc.perform(owner.as(get(Paths.item(itemId))))
                .andExpect(jsonPath("$.name").value("Oat milk"))
                .andExpect(jsonPath("$.category").value("Dairy"))
                .andExpect(jsonPath("$.price").value(0.10));
    }

    @Test
    void blankFridgeNameAndBlankInviteUsernameAreRejected() throws Exception {
        Session user = register("user");

        mockMvc.perform(json(user.as(post(Paths.FRIDGE)), TestBodies.fridge("  ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());
        mockMvc.perform(user.as(Paths.invite(" "))).andExpect(status().isBadRequest());
    }

    @Test
    void outOfRangeHistoryParametersAndNonPositiveIdsAreRejected() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long itemId = addItem(owner, "Milk", 2);

        mockMvc.perform(owner.as(get(Paths.itemHistory(itemId)).param("limit", "0")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(owner.as(get(Paths.itemHistory(itemId)).param("limit", "101")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(owner.as(get(Paths.itemHistory(itemId)).param("offset", "-1")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(owner.as(get(Paths.item(-1)))).andExpect(status().isBadRequest());
        mockMvc.perform(owner.as(get(Paths.itemHistory(itemId)).param("limit", "100")))
                .andExpect(status().isOk());
    }

    @Test
    void groceryListAndGroceryItemAreValidated() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long listId = createGroceryList(owner, "Weekly");

        mockMvc.perform(json(owner.as(post(Paths.GROCERY_LISTS)), "{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());
        mockMvc.perform(json(owner.as(post(Paths.groceryItems(listId))), "{\"name\":\"Eggs\",\"quantity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.quantity").exists());
    }

    @Test
    void movingToFridgeRequiresTheItemToBelongToThatListAndValidatesEachEntry() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long listId = createGroceryList(owner, "Weekly");
        long otherListId = createGroceryList(owner, "Party");
        long itemInOtherList = addGroceryItem(owner, otherListId, "Chips");
        long itemInList = addGroceryItem(owner, listId, "Eggs");

        mockMvc.perform(json(owner.as(post(Paths.moveToFridge(listId))), TestBodies.moveToFridge(itemInOtherList)))
                .andExpect(status().isNotFound());
        mockMvc.perform(json(owner.as(post(Paths.moveToFridge(listId))), """
                        [{"groceryItemId":%d,"name":"Eggs","quantity":0}]
                        """.formatted(itemInList)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(json(owner.as(post(Paths.moveToFridge(listId))), "[]")).andExpect(status().isBadRequest());
        mockMvc.perform(owner.as(get(Paths.ITEMS)))
                .andExpect(jsonPath("$.content.length()").value(0));

        mockMvc.perform(json(owner.as(post(Paths.moveToFridge(listId))), TestBodies.moveToFridge(itemInList)))
                .andExpect(status().isCreated());
        mockMvc.perform(owner.as(get(Paths.ITEMS)))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Moved"));
    }
}
