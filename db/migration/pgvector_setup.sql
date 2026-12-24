-- Optional Neon PostgreSQL pgvector migration for TechPulse RAG.
-- Enable pgvector when using TECHPULSE_RAG_PGVECTOR_ENABLED=true.
-- Note: adjust vector dimension (e.g., 768 for nomic-embed-text, 1024 for mxbai-embed-large)
-- to match your configured SPRING_AI_OLLAMA_EMBEDDING_MODEL.

CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS article_pgvectors (
    article_id INTEGER PRIMARY KEY REFERENCES articles(id) ON DELETE CASCADE,
    content_hash VARCHAR(64) NOT NULL,
    embedding vector(768) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT (NOW() AT TIME ZONE 'UTC')
);

CREATE INDEX IF NOT EXISTS idx_article_pgvectors_cosine
    ON article_pgvectors USING hnsw (embedding vector_cosine_ops);
