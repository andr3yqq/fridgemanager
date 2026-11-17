package com.example.smartfridge.api;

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
    static final String TOKEN_JSON_PATH = "$.token";

    static String item(long id) {
        return ITEMS + "/" + id;
    }

    static String groceryList(long listId) {
        return GROCERY_LISTS + "/" + listId;
    }

    static String groceryItems(long listId) {
        return groceryList(listId) + "/items";
    }

    private Paths() {
    }
}
