package com.example.inventory.model;

import java.util.Locale;

public enum SortDirection {
    ASC,
    DESC;

    public static SortDirection fromString(String value) {
        if (value == null) {
            return DESC;
        }
        return SortDirection.valueOf(value.trim().toUpperCase(Locale.US));
    }
}
