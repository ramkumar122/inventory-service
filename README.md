# High-Throughput Inventory Query Service

A Spring Boot 3 / Java 21 service for high-throughput inventory ingestion and low-latency querying with consistent response contracts, batch writes, indexed schemas, structured logging, and observability endpoints.

## Tech Stack
- Java 21, Spring Boot 3, JDBC
- PostgreSQL + Flyway
- Docker (app + database)
- JUnit + Testcontainers

## Quick Start (Docker)
```bash
docker compose up --build
```

The service starts on `http://localhost:8080`.

## Web UI
The inventory console is served from the backend at `http://localhost:8080`.
It supports batch ingest, CSV upload, and query/filter workflows against the API.

## Local Run (Maven)
```bash
mvn spring-boot:run
```

Start PostgreSQL locally or use Docker for the database only:
```bash
docker compose up db
```

## API Overview
All responses use a consistent envelope:
```json
{
  "status": "success",
  "requestId": "...",
  "data": {},
  "error": null,
  "meta": {}
}
```

### Batch Ingest (JSON)
`POST /api/v1/inventory/batch`

```json
{
  "items": [
    {
      "sku": "SKU-001",
      "location": "WH-1",
      "quantity": 120,
      "status": "AVAILABLE",
      "source": "erp",
      "attributes": { "category": "electronics" }
    }
  ]
}
```

Supported status values: `AVAILABLE`, `RESERVED`, `DAMAGED`, `IN_TRANSIT`, `OUT_OF_STOCK`.

### File Upload (CSV)
`POST /api/v1/inventory/upload` with `multipart/form-data`.

CSV headers:
```
sku,location,quantity,status,source,attributes
```

`attributes` is JSON (optional). Example row:
```
SKU-001,WH-1,120,AVAILABLE,erp,"{\"category\":\"electronics\"}"
```

### Query Inventory
`GET /api/v1/inventory`

Filters:
- `sku`
- `location`
- `status` (comma-separated)
- `minQuantity`
- `maxQuantity`
- `updatedAfter` / `updatedBefore` (ISO-8601)

Pagination/sort:
- `page` (default 0)
- `size` (default 50, max 500)
- `sort` (e.g. `updatedAt,desc`)

Example:
```bash
curl "http://localhost:8080/api/v1/inventory?status=AVAILABLE&size=25&sort=updatedAt,desc"
```

### Health Checks
- `GET /actuator/health`
- `GET /actuator/health/liveness`
- `GET /actuator/health/readiness`

## Performance Features
- Batch JDBC upserts with PostgreSQL `ON CONFLICT`
- HikariCP pooling (tunable in `application.yml`)
- Indexed columns for fast filter queries
- Structured JSON logging

## Load Testing
A k6 script is provided:
```bash
k6 run loadtest/k6-inventory.js
```

You can override the base URL:
```bash
BASE_URL=http://localhost:8080 k6 run loadtest/k6-inventory.js
```

## Configuration
Key settings in `src/main/resources/application.yml`:
- `inventory.ingest.batch-size`
- `inventory.ingest.max-request-items`
- `inventory.query.default-page-size`
- `inventory.query.max-page-size`
- `spring.datasource.hikari.*`

## Notes
- Inventory rows are upserted by `(sku, location)`.
- `created_at` is preserved on updates; `updated_at` is updated on each upsert.
