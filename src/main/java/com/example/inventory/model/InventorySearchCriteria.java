package com.example.inventory.model;

import java.time.Instant;
import java.util.List;

public record InventorySearchCriteria(
    String sku,
    String location,
    List<InventoryStatus> status,
    Integer minQuantity,
    Integer maxQuantity,
    Instant updatedAfter,
    Instant updatedBefore
) {
}
