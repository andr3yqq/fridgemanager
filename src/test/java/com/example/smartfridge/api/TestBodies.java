package com.example.smartfridge.api;

/** Request bodies used by the integration tests. */
final class TestBodies {

    static String fridge(String name) {
        return """
                {"name":"%s"}
                """.formatted(name);
    }

    static String item(String name, int quantity) {
        return """
                {"name":"%s","quantity":%d,"category":"Dairy","expirationDate":"2030-01-10"}
                """.formatted(name, quantity);
    }

    static String item(String name, int quantity, long version) {
        return """
                {"name":"%s","quantity":%d,"category":"Dairy","expirationDate":"2030-01-10","version":%d}
                """.formatted(name, quantity, version);
    }

    static String groceryList(String name) {
        return """
                {"name":"%s","description":"weekly"}
                """.formatted(name);
    }

    static String groceryItem(String name) {
        return """
                {"name":"%s","quantity":1,"category":"Dairy"}
                """.formatted(name);
    }

    static String moveToFridge(long groceryItemId) {
        return """
                [{"groceryItemId":%d,"name":"Moved","quantity":1}]
                """.formatted(groceryItemId);
    }

    private TestBodies() {
    }
}
