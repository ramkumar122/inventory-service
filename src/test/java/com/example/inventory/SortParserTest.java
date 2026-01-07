package com.example.inventory;

import com.example.inventory.exception.BadRequestException;
import com.example.inventory.model.Sort;
import com.example.inventory.model.SortDirection;
import com.example.inventory.util.SortParser;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SortParserTest {
    @Test
    void parsesValidSort() {
        SortParser parser = new SortParser(Map.of("quantity", "quantity"), "quantity,desc");
        Sort sort = parser.parse("quantity,asc");

        assertEquals("quantity", sort.apiField());
        assertEquals("quantity", sort.column());
        assertEquals(SortDirection.ASC, sort.direction());
    }

    @Test
    void rejectsUnsupportedField() {
        SortParser parser = new SortParser(Map.of("quantity", "quantity"), "quantity,desc");
        assertThrows(BadRequestException.class, () -> parser.parse("status,asc"));
    }
}
