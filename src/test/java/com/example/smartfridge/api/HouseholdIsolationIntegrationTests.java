package com.example.smartfridge.api;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Household isolation: a user of household 2 (or of no household) gets 404 on every endpoint that addresses
 * a resource of household 1, never sees its data, and cannot change it.
 */
class HouseholdIsolationIntegrationTests extends ApiIntegrationTest {

    private static final String SECRET_ITEM = "household-one-secret-item";
    private static final String SECRET_LIST = "household-one-secret-list";
    private static final String SECRET_GROCERY = "household-one-secret-grocery";

    @TestFactory
    List<DynamicTest> everyEndpointHidesAnotherHouseholdsResources() throws Exception {
        Session owner = register("victim");
        createFridge(owner, "Household one");
        long itemId = addItem(owner, SECRET_ITEM, 3);
        long listId = createGroceryList(owner, SECRET_LIST);
        long groceryItemId = addGroceryItem(owner, listId, SECRET_GROCERY);
        Session pendingInvitee = register("invitee");
        long inviteId = invite(owner, pendingInvitee);

        Session otherHousehold = register("intruder");
        createFridge(otherHousehold, "Household two");
        Session noHousehold = register("drifter");

        Map<String, Supplier<MockHttpServletRequestBuilder>> attacks = new LinkedHashMap<>();
        attacks.put("read item", () -> get(Paths.item(itemId)));
        attacks.put("read item history", () -> get(Paths.itemHistory(itemId)));
        attacks.put("update item", () -> json(put(Paths.item(itemId)), TestBodies.item("hacked", 99)));
        attacks.put("delete item", () -> delete(Paths.item(itemId)));
        attacks.put("read grocery list", () -> get(Paths.groceryList(listId)));
        attacks.put("read grocery list history", () -> get(Paths.groceryListHistory(listId)));
        attacks.put("update grocery list",
                () -> json(put(Paths.groceryList(listId)), TestBodies.groceryList("hacked")));
        attacks.put("delete grocery list", () -> delete(Paths.groceryList(listId)));
        attacks.put("read grocery items", () -> get(Paths.groceryItems(listId)));
        attacks.put("add grocery item",
                () -> json(post(Paths.groceryItems(listId)), TestBodies.groceryItem("hacked")));
        attacks.put("read grocery item history", () -> get(Paths.groceryItemHistory(listId, groceryItemId)));
        attacks.put("update grocery item",
                () -> json(put(Paths.groceryItemUpdate(listId, groceryItemId)), TestBodies.groceryItem("hacked")));
        attacks.put("mark grocery item purchased", () -> Paths.purchase(listId, groceryItemId, true));
        attacks.put("delete grocery item", () -> delete(Paths.groceryItem(listId, groceryItemId)));
        attacks.put("move purchased items to fridge",
                () -> json(post(Paths.moveToFridge(listId)), TestBodies.moveToFridge(groceryItemId)));
        attacks.put("accept someone else's invite", () -> Paths.acceptInvite(inviteId));

        List<DynamicTest> tests = new ArrayList<>();
        Map<String, Session> intruders = new LinkedHashMap<>();
        intruders.put("member of another household", otherHousehold);
        intruders.put("user without a household", noHousehold);
        intruders.forEach((who, intruder) -> attacks.forEach((what, request) ->
                tests.add(dynamicTest(who + ": " + what, () -> mockMvc.perform(intruder.as(request.get()))
                        .andExpect(status().isNotFound())
                        .andExpect(content().string(not(containsString(SECRET_ITEM))))
                        .andExpect(content().string(not(containsString(SECRET_LIST))))
                        .andExpect(content().string(not(containsString(SECRET_GROCERY))))))));

        tests.add(dynamicTest("list endpoints of the other household show none of the data", () -> {
            for (String listEndpoint : List.of(Paths.ITEMS, Paths.GROCERY_LISTS, Paths.ACTIVITY, Paths.INVITES)) {
                mockMvc.perform(otherHousehold.as(get(listEndpoint)))
                        .andExpect(status().isOk())
                        .andExpect(content().string(not(containsString("household-one-secret"))))
                        .andExpect(content().string(not(containsString(owner.username()))));
            }
        }));

        tests.add(dynamicTest("household one's data is untouched after all attempts", () -> {
            mockMvc.perform(owner.as(get(Paths.item(itemId))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value(SECRET_ITEM))
                    .andExpect(jsonPath("$.quantity").value(3));
            mockMvc.perform(owner.as(get(Paths.groceryList(listId))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value(SECRET_LIST));
            mockMvc.perform(owner.as(get(Paths.groceryItems(listId))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$..[?(@.id == %d)].name".formatted(groceryItemId)).value(SECRET_GROCERY))
                    .andExpect(jsonPath("$..[?(@.id == %d)].purchased".formatted(groceryItemId)).value(false));
            mockMvc.perform(owner.as(get(Paths.ITEMS)))
                    .andExpect(jsonPath("$.content.length()").value(1));
        }));
        return tests;
    }

    @Test
    void memberWhoLeavesLosesAccessImmediatelyWithTheSameToken() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long itemId = addItem(owner, "Cheese", 1);
        Session member = joinAsMember(owner, "member");
        mockMvc.perform(member.as(get(Paths.item(itemId)))).andExpect(status().isOk());

        mockMvc.perform(member.as(post(Paths.LEAVE))).andExpect(status().is2xxSuccessful());

        mockMvc.perform(member.as(get(Paths.item(itemId)))).andExpect(status().isNotFound());
        mockMvc.perform(member.as(get(Paths.ITEMS))).andExpect(status().isNotFound());
        mockMvc.perform(member.as(json(put(Paths.item(itemId)), TestBodies.item("hacked", 1))))
                .andExpect(status().isNotFound());
    }

    @Test
    void householdIsTakenFromTheTokenNotFromTheRequestBody() throws Exception {
        Session owner = register("victim");
        long victimFridgeId = createFridge(owner, "Household one");
        Session intruder = register("intruder");
        long intruderFridgeId = createFridge(intruder, "Household two");

        mockMvc.perform(json(intruder.as(post(Paths.ITEMS)), """
                        {"name":"Planted","quantity":1,"fridgeId":%d,"id":123456}
                        """.formatted(victimFridgeId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fridgeId").value(intruderFridgeId));
        mockMvc.perform(owner.as(get(Paths.ITEMS)))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void onlyTheOwnerCanDeleteTheFridge() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        Session member = joinAsMember(owner, "member");

        mockMvc.perform(member.as(delete(Paths.FRIDGE))).andExpect(status().isForbidden());
        mockMvc.perform(owner.as(get(Paths.FRIDGE))).andExpect(status().isOk());
        mockMvc.perform(owner.as(post(Paths.LEAVE))).andExpect(status().isForbidden());
        mockMvc.perform(owner.as(delete(Paths.FRIDGE))).andExpect(status().isNoContent());
        mockMvc.perform(member.as(get(Paths.FRIDGE))).andExpect(status().isNotFound());
    }
}
