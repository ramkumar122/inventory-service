package com.example.inventory.api;

import com.example.inventory.util.RequestContext;
import java.util.Map;

public final class ApiResponses {
    private ApiResponses() {
    }

    public static <T> ApiResponse<T> success(T data, Map<String, Object> meta) {
        return new ApiResponse<>("success", RequestContext.requestId(), data, null, meta);
    }

    public static ApiResponse<Void> success() {
        return new ApiResponse<>("success", RequestContext.requestId(), null, null, null);
    }

    public static ApiResponse<Void> error(String code, String message, Object details) {
        ApiError error = new ApiError(code, message, details);
        return new ApiResponse<>("error", RequestContext.requestId(), null, error, null);
    }
}
