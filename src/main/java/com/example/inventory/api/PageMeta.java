package com.example.inventory.api;

public record PageMeta(
    int page,
    int size,
    long totalElements,
    int totalPages,
    String sort
) {
}
