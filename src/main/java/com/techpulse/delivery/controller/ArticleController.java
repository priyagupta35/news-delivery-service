package com.techpulse.delivery.controller;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.techpulse.delivery.dto.ArticleRequest;
import com.techpulse.delivery.exception.ResourceNotFoundException;
import com.techpulse.delivery.model.Article;
import com.techpulse.delivery.service.ArticleService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/articles")
@Tag(name = "Articles", description = "News article retrieval, management, and ingestion trigger")
public class ArticleController {

    private final ArticleService articleService;

    public ArticleController(ArticleService articleService) {
        this.articleService = articleService;
    }

    @Operation(summary = "Retrieve all articles")
    @GetMapping
    public ResponseEntity<List<Article>> getAllArticles() {
        return ResponseEntity.ok(articleService.getAllArticles());
    }

    @Operation(summary = "Retrieve all articles with pagination and sorting")
    @GetMapping("/paged")
    public ResponseEntity<Page<Article>> getAllArticlesPaged(
            @PageableDefault(size = 20, sort = "publishedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(articleService.getArticles(pageable));
    }

    @Operation(summary = "Retrieve an article by ID")
    @GetMapping("/{id}")
    public ResponseEntity<Article> getArticleById(@PathVariable int id) {
        Article article = articleService.getArticleById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Article not found with id: " + id));
        return ResponseEntity.ok(article);
    }

    @Operation(summary = "Retrieve approved articles")
    @GetMapping("/approved")
    public ResponseEntity<List<Article>> getApprovedArticles() {
        return ResponseEntity.ok(articleService.getApprovedArticles());
    }

    @Operation(summary = "Retrieve approved articles with pagination and sorting")
    @GetMapping("/approved/paged")
    public ResponseEntity<Page<Article>> getApprovedArticlesPaged(
            @PageableDefault(size = 20, sort = "publishedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(articleService.getApprovedArticles(pageable));
    }

    @Operation(summary = "Retrieve articles by category ID")
    @GetMapping("/category/{categoryId}")
    public ResponseEntity<List<Article>> getByCategory(@PathVariable int categoryId) {
        return ResponseEntity.ok(articleService.getArticlesByCategory(categoryId));
    }

    @Operation(summary = "Retrieve articles by category ID with pagination and sorting")
    @GetMapping("/category/{categoryId}/paged")
    public ResponseEntity<Page<Article>> getByCategoryPaged(
            @PathVariable int categoryId,
            @PageableDefault(size = 20, sort = "publishedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(articleService.getArticlesByCategory(categoryId, pageable));
    }

    @Operation(summary = "Create an article (Contributor or Admin)")
    @PostMapping
    public ResponseEntity<Article> createArticle(@Valid @RequestBody ArticleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(articleService.createArticle(request));
    }

    @Operation(summary = "Trigger News Ingestion Service (Admin only)")
    @PostMapping("/fetch")
    public ResponseEntity<String> fetchNews() {
        return ResponseEntity.ok(articleService.triggerIngestion());
    }

    @Operation(summary = "Delete an article by ID (Admin only)")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteArticle(@PathVariable int id) {
        articleService.deleteArticle(id);
        return ResponseEntity.noContent().build();
    }
}
