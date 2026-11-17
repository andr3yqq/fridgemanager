package com.example.smartfridge.exceptions;



public class UserDoesNotHaveFridgeException extends RuntimeException {
    public UserDoesNotHaveFridgeException(String message) {
        super(message);
    }
}
