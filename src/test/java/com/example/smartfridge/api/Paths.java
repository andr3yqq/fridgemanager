package com.example.smartfridge.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Routes used by the integration tests, kept in one place so a route change is a one-line edit. */
final class Paths {
    static final String V1 = "/api/v1";
    static final String REGISTER = V1 + "/auth/register";
    static final String LOGIN = V1 + "/auth/login";
    static final String REFRESH = V1 + "/auth/refresh";
    static final String LOGOUT = V1 + "/auth/logout";
    static final String ME = V1 + "/users/me";
    static final String PASSWORD = ME + "/password";
    static final String FRIDGE = V1 + "/fridge";
    static final String ITEMS = FRIDGE + "/items";
    static final String ACTIVITY = FRIDGE + "/activity";
    static final String FRIDGE_INVITES = FRIDGE + "/invites";
    static final String MEMBERS = FRIDGE + "/members";
    static final String OWNER = FRIDGE + "/owner";
    static final String INVITES = V1 + "/invites";
    static final String GROCERY_LISTS = V1 + "/grocery-lists";
    static final String TOKEN_JSON_PATH = "$.accessToken";

    static String item(long id) {
        return ITEMS + "/" + id;
    }

    static String consume(long id) {
        return item(id) + "/consume";
    }

    static String restock(long id) {
        return item(id) + "/restock";
    }

    static String itemHistory(long id) {
        return item(id) + "/history";
    }

    static String groceryList(long listId) {
        return GROCERY_LISTS + "/" + listId;
    }

    static String groceryListHistory(long listId) {
        return groceryList(listId) + "/history";
    }

    static String groceryItems(long listId) {
        return groceryList(listId) + "/items";
    }

    static String groceryItem(long listId, long itemId) {
        return groceryItems(listId) + "/" + itemId;
    }

    static String groceryItemHistory(long listId, long itemId) {
        return groceryItem(listId, itemId) + "/history";
    }

    static String moveToFridge(long listId) {
        return groceryList(listId) + "/move-to-fridge";
    }

    static MockHttpServletRequestBuilder purchase(long listId, long itemId, boolean purchased) {
        return patch(groceryItem(listId, itemId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"purchased\":" + purchased + "}");
    }

    static MockHttpServletRequestBuilder invite(String username) {
        return post(FRIDGE_INVITES)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\"}");
    }

    static MockHttpServletRequestBuilder acceptInvite(long inviteId) {
        return post(INVITES + "/" + inviteId + "/accept");
    }

    static MockHttpServletRequestBuilder leave() {
        return delete(FRIDGE + "/members/me");
    }

    private Paths() {}
}
