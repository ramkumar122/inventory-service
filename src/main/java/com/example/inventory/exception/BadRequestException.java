package com.example.inventory.exception;

import org.springframework.http.HttpStatus;

public class BadRequestException extends ApiException {
    public BadRequestException(String code, String message, Object details) {
        super(HttpStatus.BAD_REQUEST, code, message, details);
    }

    public BadRequestException(String code, String message) {
        super(HttpStatus.BAD_REQUEST, code, message, null);
    }
}
