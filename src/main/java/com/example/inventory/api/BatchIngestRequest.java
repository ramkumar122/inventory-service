package com.example.inventory.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record BatchIngestRequest(
    @NotEmpty List<@Valid InventoryItemUpsertRequest> items
) {
}
