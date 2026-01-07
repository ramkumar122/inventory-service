package com.example.inventory.api;

import java.util.Map;

public record ApiResponse<T>(
    String status,
    String requestId,
    T data,
    ApiError error,
    Map<String, Object> meta
) {
}
