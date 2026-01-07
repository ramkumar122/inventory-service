package com.example.inventory.model;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record InventoryItem(
    UUID id,
    String sku,
    String location,
    int quantity,
    InventoryStatus status,
    String source,
    Map<String, Object> attributes,
    Instant createdAt,
    Instant updatedAt
) {
}
