package com.example.inventory.api;

import com.example.inventory.model.InventoryStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Map;

public record InventoryItemUpsertRequest(
    @NotBlank String sku,
    @NotBlank String location,
    @NotNull @Min(0) Integer quantity,
    @NotNull InventoryStatus status,
    String source,
    Map<String, Object> attributes
) {
}
