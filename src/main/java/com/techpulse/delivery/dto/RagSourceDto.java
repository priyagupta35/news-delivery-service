package com.techpulse.delivery.dto;

import java.time.LocalDateTime;

public class RagSourceDto {

    private int articleId;
    private String title;
    private String url;
    private String sourceName;
    private String categoryName;
    private LocalDateTime publishedAt;
    private double similarity;

    public RagSourceDto() {}

    public RagSourceDto(
            int articleId,
            String title,
            String url,
            String sourceName,
            String categoryName,
            LocalDateTime publishedAt,
            double similarity) {
        this.articleId = articleId;
        this.title = title;
        this.url = url;
        this.sourceName = sourceName;
        this.categoryName = categoryName;
        this.publishedAt = publishedAt;
        this.similarity = similarity;
    }

    public int getArticleId() { return articleId; }
    public void setArticleId(int articleId) { this.articleId = articleId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }

    public double getSimilarity() { return similarity; }
    public void setSimilarity(double similarity) { this.similarity = similarity; }
}
