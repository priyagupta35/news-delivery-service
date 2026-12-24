# News Delivery Service

User-facing REST API, RBAC security gateway, platform statistics, and Spring AI / RAG microservice for the **TechPulse** news platform.

---

## Architecture Overview

```
  Client / Web Dashboard (/)
             │
             │ HTTP / Bearer JWT
             ▼
  ┌──────────────────────────────────────────────────────────┐
  │            News Delivery Service (Port 8080)             │
  │  • Spring Security 6 + Stateless JWT Auth & RBAC         │
  │  • REST Controllers → Services → JPA Repositories        │
  │  • Spring AI Summarization + RAG (Embeddings + QA)       │
  │  • OpenAPI / Swagger UI (/swagger-ui/index.html)         │
  └────────────┬─────────────────────────────┬───────────────┘
               │                             │
               │ JDBC / JPA                  │ POST /api/ingestion/fetch
               ▼                             ▼
  ┌─────────────────────────┐   ┌────────────────────────────┐
  │ PostgreSQL (Neon Cloud) │   │   News Ingestion Service   │
  │  (Shared Articles DB +  │   │         (Port 8081)        │
  │   article_embeddings)   │   └────────────────────────────┘
  └─────────────────────────┘
               ▲
               │ HTTP (Chat & Embeddings)
  ┌─────────────────────────┐
  │  Ollama LLM Server      │
  │  (Chat + Embed Models)  │
  └─────────────────────────┘
```

---

## Technology Stack

- **Java 17**
- **Spring Boot 3.5.16** (Web MVC, Data JPA, Security, Validation, Actuator, Log4j2)
- **Spring AI 1.0.0-M6** (`spring-ai-ollama-spring-boot-starter`)
- **JWT (`io.jsonwebtoken` 0.11.5)** with HS256 minimum 256-bit key validation
- **PostgreSQL** (Neon Serverless in production) & **H2** (test profile)
- **Springdoc OpenAPI 2.8.6** (Swagger UI)
- **JUnit 5 & Mockito**
- **Docker** (multi-stage Temurin 17 build for Render)

---

## Features

- **Stateless JWT Authentication & RBAC**:
  - BCrypt password hashing.
  - Self-registration restricted to `READER` and `CONTRIBUTOR` roles (`ADMIN` self-registration is rejected).
  - Role enforcement across `ROLE_READER`, `ROLE_CONTRIBUTOR`, and `ROLE_ADMIN`.
  - Structured JSON `401 Unauthorized`, `403 Forbidden`, `400 Validation`, `404`, `409`, and `503` error responses.
- **Articles & Categories API**:
  - Backward-compatible list endpoints plus paginated & sorted endpoints (`/paged`).
  - URL SHA-256 deduplication (`url_hash`) and database indexes on `url`, `url_hash`, `status`, `published_at`, `category_id`, `source_id`.
- **Community Insights**:
  - Contributors and Admins submit posts (`PENDING` state); Admins approve or reject submissions.
- **Platform Statistics (`/api/stats`) & Health (`/api/health`, `/actuator/health`)**:
  - Live article/community counts, category/source breakdowns, 7-day publication counts, RAG index counts, and Ingestion Service status check.
- **AI Summarization & RAG Question Answering (`/api/rag/*`)**:
  - Generates and caches SHA-256 content-hashed article embeddings via Spring AI `EmbeddingModel` so unchanged articles are not re-embedded.
  - Semantic similarity search (`GET /api/rag/search`) and grounded Q&A with original article URL citations (`POST /api/rag/ask`).
  - Supports portable JPA cosine similarity by default and optional PostgreSQL `pgvector` mode (`TECHPULSE_RAG_PGVECTOR_ENABLED=true`).
  - Fails gracefully with HTTP `503 Service Unavailable` when Ollama is unreachable or disabled, and reports `grounded: false` when no relevant articles match.

---

## Prerequisites

- **Java 17+**
- **Maven 3.9+** (or `./mvnw` / `mvnw.cmd`)
- **PostgreSQL** (Neon Cloud or local PostgreSQL 15+)
- *(Optional for AI/RAG)* **Ollama** running locally or remotely with chat and embedding models (for example `deepseek-r1:1.5b` and `nomic-embed-text`)

---

## Local Installation & Setup

1. **Clone the repository**
   ```bash
   git clone https://github.com/priyagupta35/news-delivery-service.git
   cd news-delivery-service
   ```

2. **Configure environment or local properties**
   Copy the example file for local development (`src/main/resources/application.properties` is gitignored):
   ```bash
   cp src/main/resources/application.properties.example src/main/resources/application.properties
   ```
   Or supply environment variables directly (see below).

3. **Run the service**
   ```bash
   # Linux / macOS
   ./mvnw spring-boot:run

   # Windows
   .\mvnw.cmd spring-boot:run
   ```
   The dashboard and API start at `http://localhost:8080`.

---

## Environment Variables (Placeholders)

| Variable | Description | Example / Default |
| :--- | :--- | :--- |
| `PORT` | HTTP server port | `8080` |
| `SPRING_DATASOURCE_URL` | PostgreSQL JDBC URL | `jdbc:postgresql://your-neon-host.neon.tech:5432/neondb?sslmode=require` |
| `SPRING_DATASOURCE_USERNAME` | Database user | `your_db_username` |
| `SPRING_DATASOURCE_PASSWORD` | Database password | `your_db_password` |
| `JWT_SECRET` | HS256 signing key (min 32 bytes) | `replace_with_at_least_32_byte_random_secret` |
| `JWT_EXPIRATION` | Token lifetime in ms | `86400000` |
| `INGESTION_SERVICE_URL` | Base URL of Ingestion Service | `http://localhost:8081` |
| `INGESTION_INTERNAL_API_KEY` | Optional shared key for `POST /api/ingestion/fetch` | *(empty by default)* |
| `CORS_ALLOWED_ORIGINS` | Comma-separated CORS origins | `http://localhost:8080,http://localhost:3000` |
| `SPRING_AI_OLLAMA_BASE_URL` | Ollama server base URL | `http://localhost:11434` |
| `SPRING_AI_OLLAMA_CHAT_ENABLED` | Enable Ollama chat model | `true` |
| `SPRING_AI_OLLAMA_CHAT_MODEL` | Ollama chat model name | `deepseek-r1:1.5b` |
| `SPRING_AI_OLLAMA_EMBEDDING_ENABLED` | Enable Ollama embedding model | `true` |
| `SPRING_AI_OLLAMA_EMBEDDING_MODEL` | Ollama embedding model name | `nomic-embed-text` |
| `TECHPULSE_RAG_ENABLED` | Enable RAG endpoints | `true` |
| `TECHPULSE_RAG_TOP_K` | Default retrieval limit | `5` |
| `TECHPULSE_RAG_MIN_SIMILARITY` | Minimum cosine similarity (0–1) | `0.35` |
| `TECHPULSE_RAG_PGVECTOR_ENABLED` | Use PostgreSQL `pgvector` table | `false` |

---

## Database Setup

- Hibernate (`spring.jpa.hibernate.ddl-auto=update`) automatically creates/updates `articles`, `categories`, `sources`, `users`, `community_posts`, and `article_embeddings`.
- **Optional `pgvector` setup on Neon PostgreSQL**:
  Run [`db/migration/pgvector_setup.sql`](db/migration/pgvector_setup.sql) against your Neon database to enable the `vector` extension and `article_pgvectors` HNSW index, then set `TECHPULSE_RAG_PGVECTOR_ENABLED=true`.

---

## API Endpoints

Interactive OpenAPI docs: `GET /swagger-ui/index.html` and `GET /v3/api-docs`.

### Authentication (`/api/auth`)
| Method | Path | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register` | Public | Register `READER` or `CONTRIBUTOR` |
| `POST` | `/api/auth/login` | Public | Authenticate and receive JWT |

### Articles (`/api/articles`)
| Method | Path | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/articles` | Public | List all articles |
| `GET` | `/api/articles/paged` | Public | Paginated & sorted articles (`page`, `size`, `sort`) |
| `GET` | `/api/articles/approved` | Public | List approved articles |
| `GET` | `/api/articles/approved/paged` | Public | Paginated & sorted approved articles |
| `GET` | `/api/articles/{id}` | Public | Get article by ID |
| `GET` | `/api/articles/category/{categoryId}` | Public | Filter articles by category |
| `GET` | `/api/articles/category/{categoryId}/paged` | Public | Paginated filter by category |
| `GET` | `/api/articles/{id}/summary` | Public | Generate AI article summary |
| `POST` | `/api/articles` | `CONTRIBUTOR`, `ADMIN` | Create an article |
| `POST` | `/api/articles/fetch` | `ADMIN` | Trigger News Ingestion Service |
| `DELETE` | `/api/articles/{id}` | `ADMIN` | Delete article |

### Categories (`/api/categories`)
| Method | Path | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/categories` | Public | List categories |
| `POST` | `/api/categories` | `ADMIN` | Create category |

### Community Posts (`/api/community-posts`)
| Method | Path | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/community-posts` | Public | List approved community posts |
| `GET` | `/api/community-posts/paged` | Public | Paginated approved community posts |
| `GET` | `/api/community-posts/{id}` | Public | Get community post by ID |
| `POST` | `/api/community-posts` | `CONTRIBUTOR`, `ADMIN` | Submit a post (`PENDING`) |
| `PUT` | `/api/community-posts/{id}/status?status=APPROVED` | `ADMIN` | Approve/reject post |

### AI & RAG (`/api/rag`)
| Method | Path | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/rag/ask` | Public | Grounded Q&A with source URL citations |
| `GET` | `/api/rag/search?q=...&topK=5` | Public | Semantic similarity article search |
| `POST` | `/api/rag/index?force=false` | `ADMIN` | Generate/refresh embeddings for approved articles |
| `GET` | `/api/rag/status` | Public | RAG configuration & index counts |

### Monitoring & Statistics
| Method | Path | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/stats` | Public | Article, category, source, daily, and service stats |
| `GET` | `/api/health` | Public | Service and database health check |
| `GET` | `/actuator/health` | Public | Spring Boot Actuator health probe |

---

## Authentication Usage

```bash
# 1. Register or login
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"user@example.com","password":"your_password"}'

# 2. Call protected endpoint with Bearer token
curl -X POST http://localhost:8080/api/community-posts \
  -H "Authorization: Bearer <YOUR_JWT_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"title":"Zero-day advisory","content":"Key takeaways from this week..."}'
```

---

## Testing & Building

Tests run against an isolated H2 in-memory database (`test` profile) and do not touch Neon PostgreSQL or external LLM endpoints:

```bash
# Run full test suite
./mvnw test

# Build executable JAR
./mvnw clean package
```

---

## Docker & Render Deployment

```bash
docker build -t news-delivery-service .
docker run -p 8080:8080 \
  -e PORT=8080 \
  -e SPRING_DATASOURCE_URL="jdbc:postgresql://your-neon-host.neon.tech:5432/neondb?sslmode=require" \
  -e SPRING_DATASOURCE_USERNAME="your_db_username" \
  -e SPRING_DATASOURCE_PASSWORD="your_db_password" \
  -e JWT_SECRET="replace_with_at_least_32_byte_random_secret" \
  -e INGESTION_SERVICE_URL="https://your-ingestion-service.onrender.com" \
  news-delivery-service
```

### AI / RAG Deployment Note on Render
Render web services do not run an Ollama daemon inside the Java container. To use `/api/rag/*` and `/api/articles/{id}/summary` in cloud deployment:
- Point `SPRING_AI_OLLAMA_BASE_URL` to a reachable Ollama instance with both `SPRING_AI_OLLAMA_CHAT_MODEL` and `SPRING_AI_OLLAMA_EMBEDDING_MODEL` pulled, **or**
- Set `SPRING_AI_OLLAMA_CHAT_ENABLED=false` and `SPRING_AI_OLLAMA_EMBEDDING_ENABLED=false` so the REST APIs run without AI and return `503 Service Unavailable` cleanly on AI endpoints.

---

## Known Limitations

- **Metadata-only news grounding**: Articles ingested from NewsAPI contain headlines, descriptions, source metadata, and original URLs rather than full article body text, so RAG answers are grounded in stored titles and descriptions.
- **Render free-tier cold starts**: Services spin down after inactivity; the initial request may take 30–60 seconds.
- **Local/external Ollama dependency**: AI summarization and RAG embeddings require a running Ollama server configured via `SPRING_AI_OLLAMA_BASE_URL`.
