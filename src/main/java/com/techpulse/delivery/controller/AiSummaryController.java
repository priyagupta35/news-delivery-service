package com.techpulse.delivery.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.techpulse.delivery.exception.ResourceNotFoundException;
import com.techpulse.delivery.model.Article;
import com.techpulse.delivery.service.AiSummaryService;
import com.techpulse.delivery.service.ArticleService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/articles")
@Tag(name = "AI Summarization", description = "On-demand LLM article summarization")
public class AiSummaryController {

    private final ArticleService articleService;
    private final AiSummaryService aiSummaryService;

    public AiSummaryController(ArticleService articleService, AiSummaryService aiSummaryService) {
        this.articleService = articleService;
        this.aiSummaryService = aiSummaryService;
    }

    @Operation(summary = "Generate an AI summary for an article")
    @GetMapping("/{id}/summary")
    public ResponseEntity<String> getAiSummary(@PathVariable int id) {
        Article article = articleService.getArticleById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Article not found with id: " + id));
        return ResponseEntity.ok(aiSummaryService.summariseArticle(article));
    }
}
