package com.example.inventory.model;

public record Sort(
    String apiField,
    String column,
    SortDirection direction
) {
}
