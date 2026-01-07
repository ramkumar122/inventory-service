package com.example.inventory.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "inventory")
@Validated
public class InventoryProperties {
    private final Ingest ingest = new Ingest();
    private final Query query = new Query();

    public Ingest getIngest() {
        return ingest;
    }

    public Query getQuery() {
        return query;
    }

    public static class Ingest {
        @Min(1)
        private int batchSize = 500;
        @Min(1)
        private int maxRequestItems = 5000;

        public int getBatchSize() {
            return batchSize;
        }

        public void setBatchSize(int batchSize) {
            this.batchSize = batchSize;
        }

        public int getMaxRequestItems() {
            return maxRequestItems;
        }

        public void setMaxRequestItems(int maxRequestItems) {
            this.maxRequestItems = maxRequestItems;
        }
    }

    public static class Query {
        @Min(1)
        private int defaultPageSize = 50;
        @Min(1)
        private int maxPageSize = 500;
        @NotBlank
        private String defaultSort = "updatedAt,desc";
        @NotEmpty
        private List<String> allowedSortFields = new ArrayList<>(
            List.of("updatedAt", "createdAt", "sku", "location", "quantity", "status")
        );

        public int getDefaultPageSize() {
            return defaultPageSize;
        }

        public void setDefaultPageSize(int defaultPageSize) {
            this.defaultPageSize = defaultPageSize;
        }

        public int getMaxPageSize() {
            return maxPageSize;
        }

        public void setMaxPageSize(int maxPageSize) {
            this.maxPageSize = maxPageSize;
        }

        public String getDefaultSort() {
            return defaultSort;
        }

        public void setDefaultSort(String defaultSort) {
            this.defaultSort = defaultSort;
        }

        public List<String> getAllowedSortFields() {
            return allowedSortFields;
        }

        public void setAllowedSortFields(List<String> allowedSortFields) {
            this.allowedSortFields = new ArrayList<>(allowedSortFields);
        }
    }
}
