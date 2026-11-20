package com.example.smartfridge.dtos;

/** Length and range limits shared by request validation, entity columns and the database schema. */
public final class FieldLimits {
    public static final int NAME = 100;
    public static final int DESCRIPTION = 500;
    public static final int CATEGORY = 50;
    public static final int MAX_QUANTITY = 100_000;
    public static final int MAX_HISTORY_PAGE = 100;
    public static final int MAX_BATCH = 100;

    private FieldLimits() {
    }
}
