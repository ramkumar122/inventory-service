package com.example.inventory.util;

import com.example.inventory.config.RequestIdFilter;
import java.util.Optional;
import org.slf4j.MDC;

public final class RequestContext {
    private RequestContext() {
    }

    public static String requestId() {
        return Optional.ofNullable(MDC.get(RequestIdFilter.MDC_KEY)).orElse("unknown");
    }
}
