package com.example.inventory.util;

import com.example.inventory.exception.BadRequestException;
import com.example.inventory.model.Sort;
import com.example.inventory.model.SortDirection;
import java.util.Map;

public class SortParser {
    private final Map<String, String> fieldMapping;
    private final String defaultSort;

    public SortParser(Map<String, String> fieldMapping, String defaultSort) {
        this.fieldMapping = fieldMapping;
        this.defaultSort = defaultSort;
    }

    public Sort parse(String rawSort) {
        String candidate = (rawSort == null || rawSort.isBlank()) ? defaultSort : rawSort;
        String[] parts = candidate.split(",", 2);
        String field = parts[0].trim();
        String column = fieldMapping.get(field);
        if (column == null) {
            throw new BadRequestException("INVALID_SORT", "Unsupported sort field", Map.of("field", field));
        }

        SortDirection direction;
        if (parts.length > 1 && !parts[1].isBlank()) {
            try {
                direction = SortDirection.fromString(parts[1]);
            } catch (IllegalArgumentException ex) {
                throw new BadRequestException("INVALID_SORT_DIRECTION", "Unsupported sort direction", Map.of("direction", parts[1]));
            }
        } else {
            direction = SortDirection.ASC;
        }

        return new Sort(field, column, direction);
    }
}
