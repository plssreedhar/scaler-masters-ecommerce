# product-service

Port **8082** · DB **product_db** · Cache **Redis** · Auth: verifies JWTs issued by user-service (same secret + issuer)

## Endpoints
| Method | Path | Auth | Notes |
|---|---|---|---|
| GET | `/api/v1/categories` | public | cached (`categories`, 1 h) |
| POST | `/api/v1/categories` | ADMIN | slug auto-generated; 409 if name/slug exists; evicts `categories` |
| GET | `/api/v1/products?categoryId=&page=&size=` | public | paginated, size ≤ 100, `PageResponse` JSON |
| GET | `/api/v1/products/{id}` | public | **Redis cache-aside** (`products`, 10 min) — benchmarked feature |
| GET | `/api/v1/products/search?q=&page=&size=` | public | MySQL **FULLTEXT** (name + description), relevance-ranked, q ≥ 2 chars |
| GET | `/api/v1/products/batch?ids=1,2,3` | public | ≤ 100 ids; for order-service cart pricing |
| POST | `/api/v1/products` | ADMIN | 201; 409 duplicate SKU; 404 unknown category |
| PUT | `/api/v1/products/{id}` | ADMIN | evicts cache entry; 409 on concurrent update (`@Version`) |
| DELETE | `/api/v1/products/{id}` | ADMIN | **soft delete** (`active=false`), evicts cache |

No token → 401, CUSTOMER token on a write → 403. Swagger: http://localhost:8082/swagger-ui.html

**Demo admin** (user-service Flyway V3): `admin@ecom.local` / `Admin@12345` — dev only.

## Class diagram
```mermaid
classDiagram
    class Category { Long id; String name; String slug; String description }
    class Product {
      Long id; String sku; String name; String description
      BigDecimal price; int stockQuantity; String imageUrl
      boolean active; long version
      +update(...) +deactivate()
    }
    Product "*" --> "1" Category : category (LAZY)
    class ProductRepository { <<interface>> +findWithCategoryByIdAndActiveTrue() +searchIds(q, page) +findByIdInAndActiveTrue() }
    class CategoryRepository { <<interface>> }
    class ProductService { +getById() @Cacheable +list() +search() +getByIds() +create() +update() @CacheEvict +delete() @CacheEvict }
    class CategoryService { +list() @Cacheable +create() @CacheEvict }
    class CacheConfig { products TTL 10m; categories TTL 1h; JSON values; errorHandler }
    class JwtVerifier { +verify(token) Optional~AuthenticatedUser~ }
    ProductController --> ProductService
    CategoryController --> CategoryService
    ProductService --> ProductRepository
    ProductService --> CategoryRepository
    CategoryService --> CategoryRepository
    JwtAuthenticationFilter --> JwtVerifier
```

## ER diagram
```mermaid
erDiagram
    CATEGORIES ||--o{ PRODUCTS : contains
    CATEGORIES {
      BIGINT id PK
      VARCHAR name UK
      VARCHAR slug UK
      VARCHAR description
      DATETIME created_at
    }
    PRODUCTS {
      BIGINT id PK
      VARCHAR sku UK
      VARCHAR name "FULLTEXT(name, description)"
      TEXT description
      DECIMAL price "CHECK >= 0"
      INT stock_quantity "CHECK >= 0"
      VARCHAR image_url
      BIGINT category_id FK
      BIT active
      DATETIME created_at
      DATETIME updated_at
      BIGINT version
    }
```
Indexes: `uk_products_sku`, `idx_products_category_active (category_id, active)` for category browsing,
`ftx_products_name_desc` FULLTEXT for search.

## Product detail request flow (cache-aside)
```mermaid
sequenceDiagram
    Client->>ProductController: GET /products/42
    ProductController->>ProductService: getById(42) [Spring Cache proxy]
    ProductService->>Redis: GET product-service:products::42
    alt cache hit
      Redis-->>ProductService: JSON ProductResponse
    else cache miss
      ProductService->>MySQL: SELECT p.*, c.* FROM products p JOIN categories c ... WHERE p.id=42 AND active
      MySQL-->>ProductService: row
      ProductService->>Redis: SET ... EX 600
    end
    ProductService-->>Client: 200 ProductResponse
    Note over ProductService,Redis: PUT/DELETE /products/42 → DEL product-service:products::42
```

## Key decisions
- **Cache-aside on product detail only** — highest read/write ratio; list/search pages vary too much to cache well.
  TTL bounds staleness even if an eviction is missed. Values stored as JSON (debuggable with `redis-cli`).
- **Redis failure ≠ outage:** custom `CacheErrorHandler` logs and falls through to MySQL.
- **Cache switchable** via `CACHE_TYPE=none|redis` → identical code path for the before/after benchmark.
- **FULLTEXT over `LIKE '%q%'`** — `LIKE` with a leading wildcard can't use a B-tree index (full scan);
  FULLTEXT uses an inverted index and gives relevance ranking. Elasticsearch is the documented next step (typo tolerance, facets).
- **Search in two queries** (ranked ids, then entities + category via `@EntityGraph`) — avoids N+1 and keeps relevance order.
- **Soft delete** — past orders keep referring to valid product ids.
- **`PageResponse` DTO** instead of serializing Spring's `PageImpl` (unstable JSON).
- **Stateless JWT verification** duplicated from user-service (small `JwtVerifier`); a shared security library is an improvement.
- Known limitation: eviction and DB commit aren't atomic — a concurrent read in between can re-cache old data until TTL. Fix: evict after commit (`TransactionSynchronization`) or write-through.

## Seed data
`db/seed/V100__seed_catalog.sql`: 6 categories + **10,000 products** via recursive CTE (needed so the benchmark isn't
measuring a tiny, fully-buffered table). Disable with `FLYWAY_LOCATIONS=classpath:db/migration`.

## Tests
| Test | Type | Docker |
|---|---|---|
| `ProductServiceTest` | unit: mapping, 404, SKU normalize/duplicate, unknown category, soft delete, search order, page cap, batch cap | no |
| `CategoryServiceTest` | unit: slugify, duplicate, invalid name | no |
| `ProductControllerTest` | `@WebMvcTest` + real security: public reads, 401/403/201 writes, validation, route `/search` vs `/{id}` | no |
| `ProductServiceApplicationIT` | MySQL + Redis containers: seed loaded, **cache populated then evicted on update**, FULLTEXT search, write auth | yes |

## Benchmark
See `benchmarks/product-cache/README.md` → fill `RESULTS.md`.
