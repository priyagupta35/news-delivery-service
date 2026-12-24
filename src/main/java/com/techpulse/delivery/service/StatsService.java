package com.techpulse.delivery.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.techpulse.delivery.repository.ArticleEmbeddingRepository;
import com.techpulse.delivery.repository.ArticleRepository;
import com.techpulse.delivery.repository.CategoryRepository;
import com.techpulse.delivery.repository.CommunityPostRepository;
import com.techpulse.delivery.repository.SourceRepository;

@Service
public class StatsService {

    private final ArticleRepository articleRepository;
    private final CommunityPostRepository communityPostRepository;
    private final CategoryRepository categoryRepository;
    private final SourceRepository sourceRepository;
    private final ArticleEmbeddingRepository articleEmbeddingRepository;
    private final String ingestionServiceUrl;

    public StatsService(
            ArticleRepository articleRepository,
            CommunityPostRepository communityPostRepository,
            CategoryRepository categoryRepository,
            SourceRepository sourceRepository,
            ArticleEmbeddingRepository articleEmbeddingRepository,
            @Value("${ingestion.service.url:http://localhost:8081}") String ingestionServiceUrl) {
        this.articleRepository = articleRepository;
        this.communityPostRepository = communityPostRepository;
        this.categoryRepository = categoryRepository;
        this.sourceRepository = sourceRepository;
        this.articleEmbeddingRepository = articleEmbeddingRepository;
        this.ingestionServiceUrl = ingestionServiceUrl != null ? ingestionServiceUrl.trim() : "";
    }

    public Map<String, Object> getPlatformStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("deliveryService", "UP");
        stats.put("ingestionService", checkIngestion());
        stats.put("totalArticles", articleRepository.count());
        stats.put("approvedArticles", articleRepository.countByStatus("APPROVED"));
        stats.put("approvedCommunityPosts", communityPostRepository.countByStatus("APPROVED"));
        stats.put("pendingCommunityPosts", communityPostRepository.countByStatus("PENDING"));
        stats.put("totalCategories", categoryRepository.count());
        stats.put("totalSources", sourceRepository.count());
        stats.put("indexedArticlesForRag", articleEmbeddingRepository.count());
        stats.put("articlesByCategory", toCountMap(articleRepository.countArticlesByCategory()));
        stats.put("articlesBySource", toCountMap(articleRepository.countArticlesBySource()));
        stats.put("articlesPublishedLast7Days", computeArticlesByDay(7));
        stats.put("checkedAt", OffsetDateTime.now(ZoneOffset.UTC).toString());
        return stats;
    }

    public boolean isDatabaseHealthy() {
        try {
            articleRepository.count();
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private Map<String, Long> toCountMap(List<Object[]> rows) {
        Map<String, Long> result = new LinkedHashMap<>();
        for (Object[] row : rows) {
            String key = row[0] != null ? String.valueOf(row[0]) : "Unknown";
            Long count = row[1] instanceof Number n ? n.longValue() : 0L;
            result.put(key, count);
        }
        return result;
    }

    private Map<String, Long> computeArticlesByDay(int days) {
        LocalDateTime since = LocalDate.now(ZoneOffset.UTC).minusDays(days - 1L).atStartOfDay();
        List<LocalDateTime> timestamps = articleRepository.findPublishedDatesSince(since);
        Map<String, Long> dailyCounts = new TreeMap<>();
        for (LocalDateTime ts : timestamps) {
            String day = ts.toLocalDate().toString();
            dailyCounts.merge(day, 1L, Long::sum);
        }
        return dailyCounts;
    }

    String checkIngestion() {
        if (ingestionServiceUrl.isBlank()) {
            return "DOWN";
        }
        try {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(3000);
            factory.setReadTimeout(3000);
            String healthUrl = ingestionServiceUrl.replaceAll("/+$", "") + "/api/ingestion/health";
            new RestTemplate(factory).getForObject(healthUrl, String.class);
            return "UP";
        } catch (Exception e) {
            return "DOWN";
        }
    }
}
