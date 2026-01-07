package com.example.inventory.repository;

import com.example.inventory.model.InventoryItem;
import com.example.inventory.model.InventoryItemUpsert;
import com.example.inventory.model.InventorySearchCriteria;
import com.example.inventory.model.PageRequest;
import com.example.inventory.model.PageResult;
import com.example.inventory.model.Sort;
import com.example.inventory.model.InventoryStatus;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class InventoryRepository {
    private static final String UPSERT_SQL = """
        INSERT INTO inventory_items (sku, location, quantity, status, source, attributes)
        VALUES (?, ?, ?, ?, ?, ?::jsonb)
        ON CONFLICT (sku, location) DO UPDATE SET
          quantity = EXCLUDED.quantity,
          status = EXCLUDED.status,
          source = EXCLUDED.source,
          attributes = EXCLUDED.attributes,
          updated_at = now()
        """;

    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;
    private final ObjectMapper objectMapper;

    public InventoryRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.namedParameterJdbcTemplate = new NamedParameterJdbcTemplate(jdbcTemplate);
        this.objectMapper = objectMapper;
    }

    public int upsertBatch(List<InventoryItemUpsert> items) {
        if (items.isEmpty()) {
            return 0;
        }
        int[] result = jdbcTemplate.batchUpdate(UPSERT_SQL, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                InventoryItemUpsert item = items.get(i);
                ps.setString(1, item.sku());
                ps.setString(2, item.location());
                ps.setInt(3, item.quantity());
                ps.setString(4, item.status().name());
                ps.setString(5, item.source());
                if (item.attributes() == null || item.attributes().isEmpty()) {
                    ps.setNull(6, Types.OTHER);
                } else {
                    ps.setObject(6, toJson(item.attributes()), Types.OTHER);
                }
            }

            @Override
            public int getBatchSize() {
                return items.size();
            }
        });
        return result.length;
    }

    public PageResult<InventoryItem> search(InventorySearchCriteria criteria, PageRequest pageRequest, Sort sort) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        MapSqlParameterSource params = new MapSqlParameterSource();

        if (criteria.sku() != null && !criteria.sku().isBlank()) {
            where.append(" AND sku = :sku");
            params.addValue("sku", criteria.sku());
        }
        if (criteria.location() != null && !criteria.location().isBlank()) {
            where.append(" AND location = :location");
            params.addValue("location", criteria.location());
        }
        if (criteria.status() != null && !criteria.status().isEmpty()) {
            where.append(" AND status IN (:status)");
            List<String> statusValues = criteria.status().stream().map(InventoryStatus::name).toList();
            params.addValue("status", statusValues);
        }
        if (criteria.minQuantity() != null) {
            where.append(" AND quantity >= :minQuantity");
            params.addValue("minQuantity", criteria.minQuantity());
        }
        if (criteria.maxQuantity() != null) {
            where.append(" AND quantity <= :maxQuantity");
            params.addValue("maxQuantity", criteria.maxQuantity());
        }
        if (criteria.updatedAfter() != null) {
            where.append(" AND updated_at >= :updatedAfter");
            params.addValue("updatedAfter", criteria.updatedAfter());
        }
        if (criteria.updatedBefore() != null) {
            where.append(" AND updated_at <= :updatedBefore");
            params.addValue("updatedBefore", criteria.updatedBefore());
        }

        String orderBy = " ORDER BY " + sort.column() + " " + sort.direction();
        String dataSql = """
            SELECT id, sku, location, quantity, status, source, attributes, created_at, updated_at
            FROM inventory_items
            """ + where + orderBy + " LIMIT :limit OFFSET :offset";
        String countSql = "SELECT COUNT(*) FROM inventory_items" + where;

        params.addValue("limit", pageRequest.size());
        params.addValue("offset", pageRequest.offset());

        List<InventoryItem> items = namedParameterJdbcTemplate.query(dataSql, params, new InventoryRowMapper(objectMapper));
        Long total = namedParameterJdbcTemplate.queryForObject(countSql, params, Long.class);
        return new PageResult<>(items, total == null ? 0 : total);
    }

    private String toJson(Map<String, Object> attributes) {
        try {
            return objectMapper.writeValueAsString(attributes);
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("Failed to serialize attributes", ex);
        }
    }

    private static class InventoryRowMapper implements RowMapper<InventoryItem> {
        private final ObjectMapper objectMapper;

        private InventoryRowMapper(ObjectMapper objectMapper) {
            this.objectMapper = objectMapper;
        }

        @Override
        public InventoryItem mapRow(ResultSet rs, int rowNum) throws SQLException {
            String attributesJson = rs.getString("attributes");
            Map<String, Object> attributes = null;
            if (attributesJson != null && !attributesJson.isBlank()) {
                try {
                    attributes = objectMapper.readValue(attributesJson, Map.class);
                } catch (JsonProcessingException ex) {
                    attributes = Map.of("_parseError", "invalid-json");
                }
            }
            return new InventoryItem(
                UUID.fromString(rs.getString("id")),
                rs.getString("sku"),
                rs.getString("location"),
                rs.getInt("quantity"),
                InventoryStatus.fromString(rs.getString("status")),
                rs.getString("source"),
                attributes,
                toInstant(rs.getObject("created_at")),
                toInstant(rs.getObject("updated_at"))
            );
        }

        private Instant toInstant(Object value) throws SQLException {
            if (value instanceof java.sql.Timestamp timestamp) {
                return timestamp.toInstant();
            }
            return null;
        }
    }
}
