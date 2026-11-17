package com.example.smartfridge.exceptions;


public class UserAlreadyHasFridgeException extends RuntimeException {
    public UserAlreadyHasFridgeException(String message) {
        super(message);
    }
}
