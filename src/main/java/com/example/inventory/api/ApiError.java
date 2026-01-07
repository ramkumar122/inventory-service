package com.example.inventory.api;

public record ApiError(
    String code,
    String message,
    Object details
) {
}
