package com.example.smartfridge.exceptions;

public class FridgeMemberNotFoundException extends RuntimeException {
    public FridgeMemberNotFoundException(String message) {
        super(message);
    }
}
