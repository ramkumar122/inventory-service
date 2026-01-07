package com.example.inventory.model;

import java.util.Map;

public record InventoryItemUpsert(
    String sku,
    String location,
    int quantity,
    InventoryStatus status,
    String source,
    Map<String, Object> attributes
) {
}
