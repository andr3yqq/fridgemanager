package com.example.smartfridge.exceptions;

public class GroceryListNameTakenException extends RuntimeException {
    public GroceryListNameTakenException(String name) {
        super("This fridge already has a grocery list named '" + name + "'");
    }
}
