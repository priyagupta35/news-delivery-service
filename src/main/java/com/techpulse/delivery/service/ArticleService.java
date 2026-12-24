package com.techpulse.delivery.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import com.techpulse.delivery.dto.ArticleRequest;
import com.techpulse.delivery.exception.ConflictException;
import com.techpulse.delivery.exception.ResourceNotFoundException;
import com.techpulse.delivery.exception.ServiceUnavailableException;
import com.techpulse.delivery.model.Article;
import com.techpulse.delivery.model.Category;
import com.techpulse.delivery.model.Source;
import com.techpulse.delivery.repository.ArticleRepository;
import com.techpulse.delivery.repository.CategoryRepository;
import com.techpulse.delivery.repository.SourceRepository;

@Service
public class ArticleService {

    private static final Logger logger = LogManager.getLogger(ArticleService.class);

    private final ArticleRepository articleRepository;
    private final CategoryRepository categoryRepository;
    private final SourceRepository sourceRepository;
    private final RestTemplate restTemplate;
    private final String ingestionServiceUrl;
    private final String ingestionInternalApiKey;

    public ArticleService(
            ArticleRepository articleRepository,
            CategoryRepository categoryRepository,
            SourceRepository sourceRepository,
            RestTemplate restTemplate,
            @Value("${ingestion.service.url:http://localhost:8081}") String ingestionServiceUrl,
            @Value("${ingestion.internal-api-key:}") String ingestionInternalApiKey) {
        this.articleRepository = articleRepository;
        this.categoryRepository = categoryRepository;
        this.sourceRepository = sourceRepository;
        this.restTemplate = restTemplate;
        this.ingestionServiceUrl = ingestionServiceUrl != null ? ingestionServiceUrl.trim() : "";
        this.ingestionInternalApiKey = ingestionInternalApiKey != null ? ingestionInternalApiKey.trim() : "";
    }

    public List<Article> getAllArticles() {
        return articleRepository.findAll();
    }

    public Page<Article> getArticles(Pageable pageable) {
        return articleRepository.findAll(pageable);
    }

    public Optional<Article> getArticleById(int id) {
        return articleRepository.findById(id);
    }

    public List<Article> getArticlesByCategory(int categoryId) {
        return articleRepository.findByCategoryId(categoryId);
    }

    public Page<Article> getArticlesByCategory(int categoryId, Pageable pageable) {
        return articleRepository.findByCategoryId(categoryId, pageable);
    }

    public List<Article> getApprovedArticles() {
        return articleRepository.findByStatus("APPROVED");
    }

    public Page<Article> getApprovedArticles(Pageable pageable) {
        return articleRepository.findByStatus("APPROVED", pageable);
    }

    public Article createArticle(ArticleRequest request) {
        String normalizedUrl = request.getUrl() != null ? request.getUrl().trim() : null;
        String urlHash = null;
        if (normalizedUrl != null && !normalizedUrl.isBlank()) {
            urlHash = sha256Hex(normalizedUrl);
            if (articleRepository.existsByUrlHash(urlHash) || articleRepository.existsByUrl(normalizedUrl)) {
                throw new ConflictException("An article with this URL already exists");
            }
        }

        Article article = new Article();
        article.setTitle(request.getTitle().trim());
        article.setSummary(request.getSummary() != null ? request.getSummary().trim() : null);
        article.setUrl(normalizedUrl);
        article.setUrlHash(urlHash);
        article.setImageUrl(request.getImageUrl() != null ? request.getImageUrl().trim() : null);
        article.setAuthor(request.getAuthor() != null ? request.getAuthor().trim() : null);
        article.setPublishedAt(request.getPublishedAt() != null
            ? request.getPublishedAt() : LocalDateTime.now(ZoneOffset.UTC));
        article.setType(request.getType() != null && !request.getType().isBlank()
            ? request.getType().trim().toUpperCase() : "INTERNAL");
        article.setStatus(request.getStatus() != null && !request.getStatus().isBlank()
            ? request.getStatus().trim().toUpperCase() : "APPROVED");

        Integer categoryId = request.resolveCategoryId();
        if (categoryId != null) {
            Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + categoryId));
            article.setCategory(category);
        }

        Integer sourceId = request.resolveSourceId();
        if (sourceId != null) {
            Source source = sourceRepository.findById(sourceId)
                .orElseThrow(() -> new ResourceNotFoundException("Source not found with id: " + sourceId));
            article.setSource(source);
        }

        Article saved = articleRepository.save(article);
        logger.info("Article created with id: {}", saved.getId());
        return saved;
    }

    public Article saveArticle(Article article) {
        return articleRepository.save(article);
    }

    public void deleteArticle(int id) {
        if (!articleRepository.existsById(id)) {
            throw new ResourceNotFoundException("Article not found with id: " + id);
        }
        articleRepository.deleteById(id);
        logger.info("Article deleted with id: {}", id);
    }

    public String triggerIngestion() {
        if (ingestionServiceUrl.isBlank()) {
            throw new ServiceUnavailableException("Ingestion service URL is not configured");
        }
        String ingestionUrl = ingestionServiceUrl.replaceAll("/+$", "") + "/api/ingestion/fetch";
        try {
            HttpHeaders headers = new HttpHeaders();
            if (!ingestionInternalApiKey.isEmpty()) {
                headers.set("X-Ingestion-Key", ingestionInternalApiKey);
            }
            ResponseEntity<String> response = restTemplate.exchange(
                ingestionUrl, HttpMethod.POST, new HttpEntity<>(headers), String.class);
            logger.info("Triggered ingestion service with status {}", response.getStatusCode().value());
            return "News ingestion triggered via Ingestion Service";
        } catch (RestClientException ex) {
            logger.error("Failed to reach ingestion service at {}: {}", ingestionUrl, ex.getMessage());
            throw new ServiceUnavailableException("News Ingestion Service is currently unavailable", ex);
        }
    }

    public static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
