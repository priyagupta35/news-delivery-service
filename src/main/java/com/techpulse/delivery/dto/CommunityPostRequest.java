package com.techpulse.delivery.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CommunityPostRequest {

    @NotBlank(message = "Post title is required")
    @Size(min = 3, max = 200, message = "Title must be between 3 and 200 characters")
    private String title;

    @NotBlank(message = "Post content is required")
    @Size(min = 5, max = 10000, message = "Content must be between 5 and 10000 characters")
    private String content;

    private Integer categoryId;
    private ArticleRequest.IdRef category;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public Integer getCategoryId() { return categoryId; }
    public void setCategoryId(Integer categoryId) { this.categoryId = categoryId; }

    public ArticleRequest.IdRef getCategory() { return category; }
    public void setCategory(ArticleRequest.IdRef category) { this.category = category; }

    public Integer resolveCategoryId() {
        if (categoryId != null) return categoryId;
        return category != null ? category.getId() : null;
    }
}
