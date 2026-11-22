package com.example.smartfridge.exceptions;

import lombok.Getter;

/** A request field broke a rule that can only be checked with stored data, such as the fridge's time zone. */
@Getter
public class FieldValidationException extends RuntimeException {
    private final String field;

    public FieldValidationException(String field, String message) {
        super(message);
        this.field = field;
    }
}
