package com.example.smartfridge.controllers;

/** Base paths of the versioned API. */
public final class ApiPaths {
    public static final String V1 = "/api/v1";
    public static final String AUTH = V1 + "/auth";
    public static final String ME = V1 + "/users/me";
    public static final String FRIDGE = V1 + "/fridge";
    public static final String FRIDGE_ITEMS = FRIDGE + "/items";
    public static final String INVITES = V1 + "/invites";
    public static final String GROCERY_LISTS = V1 + "/grocery-lists";

    private ApiPaths() {
    }
}
