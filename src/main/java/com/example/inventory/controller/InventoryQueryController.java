package com.example.inventory.controller;

import com.example.inventory.api.ApiResponse;
import com.example.inventory.api.ApiResponses;
import com.example.inventory.api.PageMeta;
import com.example.inventory.config.InventoryProperties;
import com.example.inventory.exception.BadRequestException;
import com.example.inventory.model.InventoryItem;
import com.example.inventory.model.InventorySearchCriteria;
import com.example.inventory.model.InventoryStatus;
import com.example.inventory.model.PageRequest;
import com.example.inventory.model.PageResult;
import com.example.inventory.model.Sort;
import com.example.inventory.service.InventoryService;
import com.example.inventory.util.InventorySortFields;
import com.example.inventory.util.SortParser;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/inventory")
@Validated
public class InventoryQueryController {
    private final InventoryService inventoryService;
    private final InventoryProperties properties;
    private final SortParser sortParser;

    public InventoryQueryController(InventoryService inventoryService, InventoryProperties properties) {
        this.inventoryService = inventoryService;
        this.properties = properties;
        this.sortParser = new SortParser(
            InventorySortFields.allowedMapping(properties.getQuery().getAllowedSortFields()),
            properties.getQuery().getDefaultSort()
        );
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<InventoryItem>>> search(
        @RequestParam(required = false) String sku,
        @RequestParam(required = false) String location,
        @RequestParam(required = false) List<InventoryStatus> status,
        @RequestParam(required = false) Integer minQuantity,
        @RequestParam(required = false) Integer maxQuantity,
        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant updatedAfter,
        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant updatedBefore,
        @RequestParam(required = false) @Min(0) Integer page,
        @RequestParam(required = false) @Min(1) Integer size,
        @RequestParam(required = false) String sort
    ) {
        int resolvedPage = page == null ? 0 : page;
        int resolvedSize = size == null ? properties.getQuery().getDefaultPageSize() : size;
        if (resolvedSize > properties.getQuery().getMaxPageSize()) {
            throw new BadRequestException("PAGE_SIZE_TOO_LARGE", "Page size exceeds limit", Map.of("maxPageSize", properties.getQuery().getMaxPageSize()));
        }
        if (minQuantity != null && maxQuantity != null && minQuantity > maxQuantity) {
            throw new BadRequestException("INVALID_RANGE", "minQuantity cannot exceed maxQuantity");
        }
        if (updatedAfter != null && updatedBefore != null && updatedAfter.isAfter(updatedBefore)) {
            throw new BadRequestException("INVALID_RANGE", "updatedAfter cannot be after updatedBefore");
        }

        Sort resolvedSort = sortParser.parse(sort);
        InventorySearchCriteria criteria = new InventorySearchCriteria(
            sku,
            location,
            status,
            minQuantity,
            maxQuantity,
            updatedAfter,
            updatedBefore
        );
        PageRequest pageRequest = new PageRequest(resolvedPage, resolvedSize);
        PageResult<InventoryItem> result = inventoryService.search(criteria, pageRequest, resolvedSort);

        int totalPages = resolvedSize == 0 ? 0 : (int) Math.ceil(result.total() / (double) resolvedSize);
        String sortValue = resolvedSort.apiField() + "," + resolvedSort.direction().name().toLowerCase();
        PageMeta meta = new PageMeta(resolvedPage, resolvedSize, result.total(), totalPages, sortValue);

        return ResponseEntity.ok(ApiResponses.success(result.items(), Map.of("page", meta)));
    }
}
