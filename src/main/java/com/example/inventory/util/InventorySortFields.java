package com.example.inventory.util;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class InventorySortFields {
    private static final Map<String, String> FIELD_TO_COLUMN = Map.of(
        "updatedAt", "updated_at",
        "createdAt", "created_at",
        "sku", "sku",
        "location", "location",
        "quantity", "quantity",
        "status", "status"
    );

    private InventorySortFields() {
    }

    public static Map<String, String> allowedMapping(List<String> allowedFields) {
        Map<String, String> mapping = new HashMap<>();
        for (String field : allowedFields) {
            if (FIELD_TO_COLUMN.containsKey(field)) {
                mapping.put(field, FIELD_TO_COLUMN.get(field));
            }
        }
        return mapping;
    }
}
