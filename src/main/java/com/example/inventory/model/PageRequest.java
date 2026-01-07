package com.example.inventory.model;

public record PageRequest(
    int page,
    int size
) {
    public int offset() {
        return page * size;
    }
}
