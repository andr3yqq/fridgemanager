package com.example.smartfridge.mappers;

import org.springframework.stereotype.Component;

/** Used by the MapStruct mappers so every mapped text field is stored without surrounding whitespace. */
@Component
public class StringTrimmer {
    public String trim(String value) {
        return value == null ? null : value.strip();
    }
}
