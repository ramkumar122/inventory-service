package com.example.inventory.controller;

import com.example.inventory.api.ApiResponse;
import com.example.inventory.api.ApiResponses;
import com.example.inventory.api.BatchIngestRequest;
import com.example.inventory.api.IngestResult;
import com.example.inventory.exception.BadRequestException;
import com.example.inventory.service.InventoryService;
import jakarta.validation.Valid;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryIngestionController {
    private final InventoryService inventoryService;

    public InventoryIngestionController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PostMapping("/batch")
    public ResponseEntity<ApiResponse<IngestResult>> ingestBatch(@Valid @RequestBody BatchIngestRequest request) {
        IngestResult result = inventoryService.ingestBatch(request);
        return ResponseEntity.ok(ApiResponses.success(result, null));
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<IngestResult>> uploadFile(@RequestPart("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new BadRequestException("EMPTY_UPLOAD", "Upload file is empty");
        }
        try {
            IngestResult result = inventoryService.ingestCsv(file.getInputStream());
            return ResponseEntity.ok(ApiResponses.success(result, null));
        } catch (IOException ex) {
            throw new BadRequestException("UPLOAD_READ_FAILED", "Unable to read upload", ex.getMessage());
        }
    }
}
