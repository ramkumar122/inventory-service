package com.example.inventory;

import com.example.inventory.api.BatchIngestRequest;
import com.example.inventory.api.InventoryItemUpsertRequest;
import com.example.inventory.model.InventoryStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class InventoryApiIntegrationTest {
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16")
        .withDatabaseName("inventory")
        .withUsername("inventory")
        .withPassword("inventory");

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void ingestAndQueryInventory() throws Exception {
        BatchIngestRequest request = new BatchIngestRequest(List.of(
            new InventoryItemUpsertRequest("SKU-100", "WH-1", 50, InventoryStatus.AVAILABLE, "test", Map.of()),
            new InventoryItemUpsertRequest("SKU-200", "WH-1", 10, InventoryStatus.AVAILABLE, "test", Map.of("tier", "A"))
        ));

        mockMvc.perform(post("/api/v1/inventory/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("success"));

        mockMvc.perform(get("/api/v1/inventory")
                .param("status", "AVAILABLE")
                .param("size", "10")
                .param("sort", "updatedAt,desc"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").isArray())
            .andExpect(jsonPath("$.meta.page.totalElements").value(2));
    }
}
