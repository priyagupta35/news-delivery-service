package com.techpulse.delivery.model;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * Persists dense vector embeddings per article alongside a SHA-256 content hash
 * so unchanged articles are not re-embedded unnecessarily.
 */
@Entity
@Table(
    name = "article_embeddings",
    indexes = {
        @Index(name = "idx_article_embeddings_article_id", columnList = "article_id", unique = true),
        @Index(name = "idx_article_embeddings_content_hash", columnList = "content_hash")
    }
)
public class ArticleEmbedding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @Column(name = "article_id", nullable = false, unique = true)
    private int articleId;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(name = "embedding_model", nullable = false, length = 120)
    private String embeddingModel;

    @Column(name = "dimensions", nullable = false)
    private int dimensions;

    @Column(name = "embedding_vector", columnDefinition = "TEXT", nullable = false)
    private String embeddingVector;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public ArticleEmbedding() {}

    @PrePersist
    @PreUpdate
    protected void touchTimestamp() {
        this.updatedAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getArticleId() { return articleId; }
    public void setArticleId(int articleId) { this.articleId = articleId; }

    public String getContentHash() { return contentHash; }
    public void setContentHash(String contentHash) { this.contentHash = contentHash; }

    public String getEmbeddingModel() { return embeddingModel; }
    public void setEmbeddingModel(String embeddingModel) { this.embeddingModel = embeddingModel; }

    public int getDimensions() { return dimensions; }
    public void setDimensions(int dimensions) { this.dimensions = dimensions; }

    public String getEmbeddingVector() { return embeddingVector; }
    public void setEmbeddingVector(String embeddingVector) { this.embeddingVector = embeddingVector; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
