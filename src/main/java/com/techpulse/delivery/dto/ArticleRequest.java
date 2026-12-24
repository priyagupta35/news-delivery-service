package com.techpulse.delivery.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ArticleRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;

    private String summary;

    @Size(max = 2000, message = "URL must not exceed 2000 characters")
    private String url;

    @Size(max = 2000, message = "Image URL must not exceed 2000 characters")
    private String imageUrl;

    @Size(max = 255, message = "Author must not exceed 255 characters")
    private String author;

    private LocalDateTime publishedAt;
    private String type;
    private String status;
    private Integer categoryId;
    private Integer sourceId;
    private IdRef category;
    private IdRef source;

    public static class IdRef {
        private Integer id;

        public Integer getId() { return id; }
        public void setId(Integer id) { this.id = id; }
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }

    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getCategoryId() { return categoryId; }
    public void setCategoryId(Integer categoryId) { this.categoryId = categoryId; }

    public Integer getSourceId() { return sourceId; }
    public void setSourceId(Integer sourceId) { this.sourceId = sourceId; }

    public IdRef getCategory() { return category; }
    public void setCategory(IdRef category) { this.category = category; }

    public IdRef getSource() { return source; }
    public void setSource(IdRef source) { this.source = source; }

    public Integer resolveCategoryId() {
        if (categoryId != null) return categoryId;
        return category != null ? category.getId() : null;
    }

    public Integer resolveSourceId() {
        if (sourceId != null) return sourceId;
        return source != null ? source.getId() : null;
    }
}
