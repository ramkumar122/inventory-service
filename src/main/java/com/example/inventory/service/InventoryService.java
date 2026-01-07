package com.example.inventory.service;

import com.example.inventory.api.BatchIngestRequest;
import com.example.inventory.api.IngestResult;
import com.example.inventory.api.InventoryItemUpsertRequest;
import com.example.inventory.config.InventoryProperties;
import com.example.inventory.exception.BadRequestException;
import com.example.inventory.model.InventoryItem;
import com.example.inventory.model.InventoryItemUpsert;
import com.example.inventory.model.InventorySearchCriteria;
import com.example.inventory.model.PageRequest;
import com.example.inventory.model.PageResult;
import com.example.inventory.model.Sort;
import com.example.inventory.repository.InventoryRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {
    private static final Logger logger = LoggerFactory.getLogger(InventoryService.class);

    private final InventoryRepository repository;
    private final InventoryProperties properties;
    private final Validator validator;
    private final ObjectMapper objectMapper;

    public InventoryService(
        InventoryRepository repository,
        InventoryProperties properties,
        Validator validator,
        ObjectMapper objectMapper
    ) {
        this.repository = repository;
        this.properties = properties;
        this.validator = validator;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public IngestResult ingestBatch(BatchIngestRequest request) {
        List<InventoryItemUpsertRequest> items = request.items();
        int maxItems = properties.getIngest().getMaxRequestItems();
        if (items.size() > maxItems) {
            throw new BadRequestException("BATCH_TOO_LARGE", "Batch size exceeds limit", Map.of("maxItems", maxItems));
        }

        Instant start = Instant.now();
        int batchSize = properties.getIngest().getBatchSize();
        int batches = 0;
        int processed = 0;
        List<InventoryItemUpsert> buffer = new ArrayList<>(batchSize);

        for (InventoryItemUpsertRequest item : items) {
            buffer.add(toUpsert(item));
            if (buffer.size() == batchSize) {
                processed += repository.upsertBatch(buffer);
                buffer.clear();
                batches++;
            }
        }
        if (!buffer.isEmpty()) {
            processed += repository.upsertBatch(buffer);
            batches++;
        }

        long durationMs = Duration.between(start, Instant.now()).toMillis();
        return new IngestResult(processed, batches, durationMs);
    }

    @Transactional
    public IngestResult ingestCsv(InputStream inputStream) {
        int batchSize = properties.getIngest().getBatchSize();
        int maxItems = properties.getIngest().getMaxRequestItems();
        Instant start = Instant.now();
        int batches = 0;
        int processed = 0;
        int rowsRead = 0;
        List<InventoryItemUpsert> buffer = new ArrayList<>(batchSize);
        List<Map<String, Object>> errors = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
             CSVParser parser = CSVFormat.DEFAULT.withFirstRecordAsHeader().withTrim().parse(reader)) {
            List<String> requiredHeaders = List.of("sku", "location", "quantity", "status");
            if (parser.getHeaderMap() == null || !parser.getHeaderMap().keySet().containsAll(requiredHeaders)) {
                throw new BadRequestException("CSV_MISSING_HEADERS", "CSV is missing required headers", Map.of("required", requiredHeaders));
            }

            for (CSVRecord record : parser) {
                rowsRead++;
                if (rowsRead > maxItems) {
                    throw new BadRequestException("UPLOAD_TOO_LARGE", "Upload exceeds max items", Map.of("maxItems", maxItems));
                }
                InventoryItemUpsertRequest request = fromCsv(record);
                Set<ConstraintViolation<InventoryItemUpsertRequest>> violations = validator.validate(request);
                if (!violations.isEmpty()) {
                    errors.add(Map.of(
                        "line", record.getRecordNumber(),
                        "errors", violations.stream().map(ConstraintViolation::getMessage).collect(Collectors.toList())
                    ));
                } else {
                    buffer.add(toUpsert(request));
                }

                if (buffer.size() == batchSize) {
                    processed += repository.upsertBatch(buffer);
                    buffer.clear();
                    batches++;
                }
            }
        } catch (IOException ex) {
            throw new BadRequestException("CSV_READ_FAILED", "Unable to read CSV upload", Map.of("reason", ex.getMessage()));
        }

        if (!errors.isEmpty()) {
            throw new BadRequestException("CSV_VALIDATION_FAILED", "CSV validation errors", Map.of("rows", errors));
        }

        if (!buffer.isEmpty()) {
            processed += repository.upsertBatch(buffer);
            batches++;
        }

        long durationMs = Duration.between(start, Instant.now()).toMillis();
        logger.info("CSV ingest processed {} items in {} ms", processed, durationMs);
        return new IngestResult(processed, batches, durationMs);
    }

    public PageResult<InventoryItem> search(InventorySearchCriteria criteria, PageRequest pageRequest, Sort sort) {
        return repository.search(criteria, pageRequest, sort);
    }

    private InventoryItemUpsert toUpsert(InventoryItemUpsertRequest request) {
        return new InventoryItemUpsert(
            request.sku(),
            request.location(),
            request.quantity(),
            request.status(),
            request.source(),
            request.attributes()
        );
    }

    private InventoryItemUpsertRequest fromCsv(CSVRecord record) {
        String sku = record.get("sku");
        String location = record.get("location");
        String quantity = record.get("quantity");
        String status = record.get("status");
        String source = record.isMapped("source") ? record.get("source") : null;
        String attributes = record.isMapped("attributes") ? record.get("attributes") : null;

        Map<String, Object> attributesMap = null;
        if (attributes != null && !attributes.isBlank()) {
            try {
                attributesMap = objectMapper.readValue(attributes, Map.class);
            } catch (JsonProcessingException ex) {
                throw new BadRequestException("CSV_INVALID_ATTRIBUTES", "Invalid JSON in attributes column", Map.of("line", record.getRecordNumber()));
            }
        }

        Integer qty = null;
        if (quantity != null && !quantity.isBlank()) {
            try {
                qty = Integer.parseInt(quantity.trim());
            } catch (NumberFormatException ex) {
                throw new BadRequestException("CSV_INVALID_QUANTITY", "Invalid quantity value", Map.of("line", record.getRecordNumber()));
            }
        }

        try {
            return new InventoryItemUpsertRequest(
                sku,
                location,
                qty,
                com.example.inventory.model.InventoryStatus.fromString(status),
                source,
                attributesMap
            );
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("CSV_INVALID_STATUS", "Invalid status value", Map.of("line", record.getRecordNumber()));
        }
    }
}
