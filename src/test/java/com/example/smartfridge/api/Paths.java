package com.example.smartfridge.api;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Routes used by the integration tests, kept in one place so a route change is a one-line edit. */
final class Paths {
    static final String REGISTER = "/auth/register";
    static final String LOGIN = "/auth/login";
    static final String ME = "/users/me";
    static final String FRIDGE = "/api/fridge";
    static final String ITEMS = "/api/fridge/items";
    static final String ACTIVITY = "/api/fridge/activity";
    static final String INVITES = "/api/fridge/invites";
    static final String LEAVE = "/api/fridge/leave";
    static final String GROCERY_LISTS = "/api/grocery";
    static final String REFRESH = "/auth/refresh";
    static final String LOGOUT = "/auth/logout";
    static final String PASSWORD = "/users/me/password";
    static final String TOKEN_JSON_PATH = "$.accessToken";

    static String item(long id) {
        return ITEMS + "/" + id;
    }

    static String groceryList(long listId) {
        return GROCERY_LISTS + "/" + listId;
    }

    static String groceryItems(long listId) {
        return groceryList(listId) + "/items";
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

    static String groceryListHistory(long listId) {
        return groceryList(listId) + "/history";
    }

    static String groceryItem(long listId, long itemId) {
        return groceryItems(listId) + "/" + itemId;
    }

    static String groceryItemUpdate(long listId, long itemId) {
        return GROCERY_LISTS + "/items/" + itemId;
    }

    static String groceryItemHistory(long listId, long itemId) {
        return GROCERY_LISTS + "/items/" + itemId + "/history";
    }

    static String moveToFridge(long listId) {
        return groceryList(listId) + "/move-to-fridge";
    }

    static MockHttpServletRequestBuilder purchase(long listId, long itemId, boolean purchased) {
        return patch(GROCERY_LISTS + "/items/" + itemId + "/purchase").param("purchased", String.valueOf(purchased));
    }

    static MockHttpServletRequestBuilder invite(String username) {
        return post(INVITES).contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\"}");
    }

    static MockHttpServletRequestBuilder acceptInvite(long inviteId) {
        return post(INVITES + "/join").contentType(MediaType.APPLICATION_JSON).content(String.valueOf(inviteId));
    }

    private Paths() {
    }
}
