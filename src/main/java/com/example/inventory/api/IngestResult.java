package com.example.inventory.api;

public record IngestResult(
    int processed,
    int batches,
    long durationMs
) {
}
