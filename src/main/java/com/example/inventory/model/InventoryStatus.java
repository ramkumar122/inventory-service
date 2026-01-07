package com.example.inventory.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

public enum InventoryStatus {
    AVAILABLE,
    RESERVED,
    DAMAGED,
    IN_TRANSIT,
    OUT_OF_STOCK;

    @JsonCreator
    public static InventoryStatus fromString(String value) {
        if (value == null) {
            return null;
        }
        return InventoryStatus.valueOf(value.trim().toUpperCase(Locale.US));
    }

    @JsonValue
    public String toJson() {
        return name();
    }
}
