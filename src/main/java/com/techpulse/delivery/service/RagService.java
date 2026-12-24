package com.techpulse.delivery.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.techpulse.delivery.dto.RagAskRequest;
import com.techpulse.delivery.dto.RagAskResponse;
import com.techpulse.delivery.dto.RagIndexResponse;
import com.techpulse.delivery.dto.RagSourceDto;
import com.techpulse.delivery.exception.BadRequestException;
import com.techpulse.delivery.exception.ServiceUnavailableException;
import com.techpulse.delivery.model.Article;
import com.techpulse.delivery.model.ArticleEmbedding;
import com.techpulse.delivery.repository.ArticleEmbeddingRepository;
import com.techpulse.delivery.repository.ArticleRepository;

/**
 * Retrieval-Augmented Generation (RAG) service combining Spring AI embeddings,
 * cosine similarity retrieval (in-DB pgvector or persisted JPA embeddings),
 * and grounded LLM answering via Spring AI ChatClient.
 */
@Service
public class RagService {

    private static final Logger logger = LogManager.getLogger(RagService.class);

    private final ArticleRepository articleRepository;
    private final ArticleEmbeddingRepository embeddingRepository;
    private final EmbeddingModel embeddingModel;
    private final ChatClient chatClient;
    private final JdbcTemplate jdbcTemplate;

    private final boolean ragEnabled;
    private final int defaultTopK;
    private final int maxTopK;
    private final double minSimilarity;
    private final boolean autoIndexOnAsk;
    private final int autoIndexBatchSize;
    private final boolean pgvectorEnabled;
    private final String chatModelName;
    private final String embeddingModelName;

    public RagService(
            ArticleRepository articleRepository,
            ArticleEmbeddingRepository embeddingRepository,
            ObjectProvider<EmbeddingModel> embeddingModelProvider,
            ObjectProvider<ChatModel> chatModelProvider,
            ObjectProvider<JdbcTemplate> jdbcTemplateProvider,
            @Value("${techpulse.rag.enabled:true}") boolean ragEnabled,
            @Value("${techpulse.rag.top-k:5}") int defaultTopK,
            @Value("${techpulse.rag.max-top-k:15}") int maxTopK,
            @Value("${techpulse.rag.min-similarity:0.35}") double minSimilarity,
            @Value("${techpulse.rag.auto-index-on-ask:true}") boolean autoIndexOnAsk,
            @Value("${techpulse.rag.auto-index-batch-size:10}") int autoIndexBatchSize,
            @Value("${techpulse.rag.pgvector.enabled:false}") boolean pgvectorEnabled,
            @Value("${spring.ai.ollama.chat.model:deepseek-r1:1.5b}") String chatModelName,
            @Value("${spring.ai.ollama.embedding.model:nomic-embed-text}") String embeddingModelName) {
        this.articleRepository = articleRepository;
        this.embeddingRepository = embeddingRepository;
        this.embeddingModel = embeddingModelProvider.getIfAvailable();
        ChatModel chatModel = chatModelProvider.getIfAvailable();
        this.chatClient = chatModel != null ? ChatClient.create(chatModel) : null;
        this.jdbcTemplate = jdbcTemplateProvider.getIfAvailable();
        this.ragEnabled = ragEnabled;
        this.defaultTopK = Math.max(1, defaultTopK);
        this.maxTopK = Math.max(this.defaultTopK, maxTopK);
        this.minSimilarity = minSimilarity;
        this.autoIndexOnAsk = autoIndexOnAsk;
        this.autoIndexBatchSize = Math.max(1, autoIndexBatchSize);
        this.pgvectorEnabled = pgvectorEnabled;
        this.chatModelName = chatModelName;
        this.embeddingModelName = embeddingModelName;
    }

    @Transactional
    public RagIndexResponse indexArticles(boolean forceReindex, Integer maxToEmbed) {
        ensureRagAndEmbeddingReady();

        List<Article> approved = articleRepository.findByStatus("APPROVED");
        int limit = maxToEmbed != null ? Math.max(1, maxToEmbed) : Integer.MAX_VALUE;
        int newlyEmbedded = 0;
        int skippedUnchanged = 0;
        int skippedInvalid = 0;
        int failed = 0;

        for (Article article : approved) {
            if (newlyEmbedded >= limit) {
                break;
            }
            String docText = buildDocumentText(article);
            if (docText == null) {
                skippedInvalid++;
                continue;
            }

            String contentHash = sha256Hex(docText);
            Optional<ArticleEmbedding> existingOpt = embeddingRepository.findByArticleId(article.getId());
            if (!forceReindex && existingOpt.isPresent()) {
                ArticleEmbedding existing = existingOpt.get();
                if (contentHash.equals(existing.getContentHash())
                        && embeddingModelName.equals(existing.getEmbeddingModel())) {
                    skippedUnchanged++;
                    continue;
                }
            }

            try {
                float[] vector = embeddingModel.embed(docText);
                if (vector == null || vector.length == 0) {
                    failed++;
                    continue;
                }
                ArticleEmbedding entity = existingOpt.orElseGet(ArticleEmbedding::new);
                entity.setArticleId(article.getId());
                entity.setContentHash(contentHash);
                entity.setEmbeddingModel(embeddingModelName);
                entity.setDimensions(vector.length);
                entity.setEmbeddingVector(serializeVector(vector));
                embeddingRepository.save(entity);

                if (pgvectorEnabled) {
                    upsertPgVector(article.getId(), contentHash, vector);
                }
                newlyEmbedded++;
            } catch (Exception ex) {
                logger.error("Failed to generate embedding for article id={}: {}", article.getId(), ex.getMessage());
                failed++;
            }
        }

        return new RagIndexResponse(
            approved.size(),
            newlyEmbedded,
            skippedUnchanged,
            skippedInvalid,
            failed,
            embeddingModelName,
            pgvectorEnabled ? "pgvector" : "jpa-cosine");
    }

    @Transactional
    public List<RagSourceDto> semanticSearch(String query, Integer requestedTopK) {
        if (query == null || query.isBlank()) {
            throw new BadRequestException("Search query must not be blank");
        }
        ensureRagAndEmbeddingReady();

        if (autoIndexOnAsk) {
            try {
                indexArticles(false, autoIndexBatchSize);
            } catch (ServiceUnavailableException ex) {
                throw ex;
            } catch (Exception ex) {
                logger.warn("Auto-indexing before query failed: {}", ex.getMessage());
            }
        }

        float[] queryVector;
        try {
            queryVector = embeddingModel.embed(query.trim());
        } catch (Exception ex) {
            logger.error("Failed to embed query via model '{}': {}", embeddingModelName, ex.getMessage());
            throw new ServiceUnavailableException(
                "Embedding service is currently unavailable. Verify Ollama is running with model '"
                    + embeddingModelName + "'.", ex);
        }

        if (queryVector == null || queryVector.length == 0) {
            throw new ServiceUnavailableException("Embedding model returned an empty vector");
        }

        int topK = resolveTopK(requestedTopK);
        if (pgvectorEnabled && jdbcTemplate != null) {
            return searchViaPgVector(queryVector, topK);
        }
        return searchViaJpaEmbeddings(queryVector, topK);
    }

    public RagAskResponse askQuestion(RagAskRequest request) {
        if (request == null || request.getQuestion() == null || request.getQuestion().isBlank()) {
            throw new BadRequestException("Question must not be blank");
        }
        ensureRagAndEmbeddingReady();
        if (chatClient == null) {
            throw new ServiceUnavailableException("AI chat model is not enabled or configured");
        }

        String question = request.getQuestion().trim();
        List<RagSourceDto> sources = semanticSearch(question, request.getTopK());

        if (sources.isEmpty()) {
            return new RagAskResponse(
                question,
                "I could not find relevant articles in the TechPulse knowledge base to answer this question reliably.",
                false,
                chatModelName,
                embeddingModelName,
                0,
                List.of());
        }

        List<Integer> articleIds = sources.stream().map(RagSourceDto::getArticleId).toList();
        Map<Integer, Article> articlesById = new HashMap<>();
        for (Article article : articleRepository.findAllById(articleIds)) {
            articlesById.put(article.getId(), article);
        }

        String context = buildPromptContext(sources, articlesById);
        String systemPrompt = "You are TechPulse AI, a factual technology news assistant. "
            + "Answer the user's question strictly using the provided TechPulse article excerpts. "
            + "Do not invent facts, dates, quotes, or details not supported by the context. "
            + "Cite relevant articles using [1], [2], etc. If the provided articles do not contain enough "
            + "information to answer completely, clearly state what is missing.";

        String userPrompt = "Question: " + question + "\n\nRetrieved TechPulse Articles:\n" + context;

        try {
            String answer = chatClient.prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .call()
                .content();

            if (answer == null || answer.isBlank()) {
                throw new ServiceUnavailableException("AI chat model returned an empty answer");
            }

            return new RagAskResponse(
                question,
                answer.trim(),
                true,
                chatModelName,
                embeddingModelName,
                sources.size(),
                sources);
        } catch (ServiceUnavailableException ex) {
            throw ex;
        } catch (Exception ex) {
            logger.error("LLM call failed during RAG Q&A: {}", ex.getMessage());
            throw new ServiceUnavailableException(
                "AI language model is currently unavailable or timed out. Ensure Ollama is running with '"
                    + chatModelName + "'.", ex);
        }
    }

    public Map<String, Object> getRagStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("ragEnabled", ragEnabled);
        status.put("embeddingModelAvailable", embeddingModel != null);
        status.put("chatModelAvailable", chatClient != null);
        status.put("embeddingModel", embeddingModelName);
        status.put("chatModel", chatModelName);
        status.put("vectorBackend", pgvectorEnabled ? "pgvector" : "jpa-cosine");
        status.put("defaultTopK", defaultTopK);
        status.put("minSimilarity", minSimilarity);
        status.put("approvedArticlesCount", articleRepository.countByStatus("APPROVED"));
        status.put("indexedArticlesCount", embeddingRepository.count());
        return status;
    }

    private List<RagSourceDto> searchViaJpaEmbeddings(float[] queryVector, int topK) {
        List<Article> approved = articleRepository.findByStatus("APPROVED");
        if (approved.isEmpty()) {
            return List.of();
        }
        Map<Integer, Article> approvedMap = new HashMap<>();
        List<Integer> ids = new ArrayList<>(approved.size());
        for (Article article : approved) {
            approvedMap.put(article.getId(), article);
            ids.add(article.getId());
        }

        List<ArticleEmbedding> embeddings = embeddingRepository.findByArticleIdIn(ids);
        List<RagSourceDto> scored = new ArrayList<>();
        for (ArticleEmbedding emb : embeddings) {
            Article article = approvedMap.get(emb.getArticleId());
            if (article == null) {
                continue;
            }
            float[] docVector = deserializeVector(emb.getEmbeddingVector());
            double similarity = cosineSimilarity(queryVector, docVector);
            if (similarity >= minSimilarity) {
                scored.add(toSourceDto(article, similarity));
            }
        }

        scored.sort(Comparator.comparingDouble(RagSourceDto::getSimilarity).reversed());
        return scored.size() > topK ? scored.subList(0, topK) : scored;
    }

    private List<RagSourceDto> searchViaPgVector(float[] queryVector, int topK) {
        String vectorLiteral = "[" + serializeVector(queryVector) + "]";
        String sql = "SELECT a.id, 1 - (p.embedding <=> ?::vector) AS similarity "
            + "FROM article_pgvectors p "
            + "JOIN articles a ON a.id = p.article_id "
            + "WHERE a.status = 'APPROVED' "
            + "ORDER BY p.embedding <=> ?::vector ASC "
            + "LIMIT ?";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, vectorLiteral, vectorLiteral, topK);
        if (rows.isEmpty()) {
            return List.of();
        }
        List<Integer> ids = rows.stream()
            .map(r -> ((Number) r.get("id")).intValue())
            .toList();
        Map<Integer, Article> byId = new HashMap<>();
        articleRepository.findAllById(ids).forEach(a -> byId.put(a.getId(), a));

        List<RagSourceDto> results = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            int id = ((Number) row.get("id")).intValue();
            double sim = ((Number) row.get("similarity")).doubleValue();
            Article article = byId.get(id);
            if (article != null && sim >= minSimilarity) {
                results.add(toSourceDto(article, sim));
            }
        }
        return results;
    }

    private void upsertPgVector(int articleId, String contentHash, float[] vector) {
        if (jdbcTemplate == null) {
            return;
        }
        String vectorLiteral = "[" + serializeVector(vector) + "]";
        String sql = "INSERT INTO article_pgvectors (article_id, content_hash, embedding) "
            + "VALUES (?, ?, ?::vector) "
            + "ON CONFLICT (article_id) DO UPDATE SET content_hash = EXCLUDED.content_hash, "
            + "embedding = EXCLUDED.embedding";
        jdbcTemplate.update(sql, articleId, contentHash, vectorLiteral);
    }

    private RagSourceDto toSourceDto(Article article, double similarity) {
        double rounded = Math.round(similarity * 10000.0) / 10000.0;
        return new RagSourceDto(
            article.getId(),
            article.getTitle(),
            article.getUrl(),
            article.getSource() != null ? article.getSource().getName() : "Unknown",
            article.getCategory() != null ? article.getCategory().getName() : "Uncategorized",
            article.getPublishedAt(),
            rounded);
    }

    private String buildPromptContext(List<RagSourceDto> sources, Map<Integer, Article> articlesById) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < sources.size(); i++) {
            RagSourceDto src = sources.get(i);
            Article article = articlesById.get(src.getArticleId());
            sb.append('[').append(i + 1).append("] Title: ").append(src.getTitle()).append('\n');
            sb.append("Source: ").append(src.getSourceName());
            if (src.getPublishedAt() != null) {
                sb.append(" | Published: ").append(src.getPublishedAt());
            }
            sb.append('\n');
            if (article != null && article.getSummary() != null && !article.getSummary().isBlank()) {
                sb.append("Summary: ").append(article.getSummary()).append('\n');
            }
            if (src.getUrl() != null && !src.getUrl().isBlank()) {
                sb.append("URL: ").append(src.getUrl()).append('\n');
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    String buildDocumentText(Article article) {
        if (article == null || article.getTitle() == null || article.getTitle().isBlank()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Title: ").append(article.getTitle().trim());
        if (article.getCategory() != null && article.getCategory().getName() != null) {
            sb.append("\nCategory: ").append(article.getCategory().getName().trim());
        }
        if (article.getSource() != null && article.getSource().getName() != null) {
            sb.append("\nSource: ").append(article.getSource().getName().trim());
        }
        if (article.getSummary() != null && !article.getSummary().isBlank()) {
            sb.append("\nSummary: ").append(article.getSummary().trim());
        }
        return sb.toString();
    }

    private int resolveTopK(Integer requestedTopK) {
        if (requestedTopK == null) {
            return defaultTopK;
        }
        return Math.max(1, Math.min(requestedTopK, maxTopK));
    }

    private void ensureRagAndEmbeddingReady() {
        if (!ragEnabled) {
            throw new ServiceUnavailableException("RAG feature is disabled by configuration");
        }
        if (embeddingModel == null) {
            throw new ServiceUnavailableException("AI embedding model is not enabled or configured");
        }
    }

    public static double cosineSimilarity(float[] a, float[] b) {
        if (a == null || b == null || a.length == 0 || a.length != b.length) {
            return 0.0;
        }
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            normA += (double) a[i] * a[i];
            normB += (double) b[i] * b[i];
        }
        double denom = Math.sqrt(normA) * Math.sqrt(normB);
        return denom == 0.0 ? 0.0 : dot / denom;
    }

    static String serializeVector(float[] vector) {
        StringBuilder sb = new StringBuilder(vector.length * 10);
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(vector[i]);
        }
        return sb.toString();
    }

    static float[] deserializeVector(String raw) {
        if (raw == null || raw.isBlank()) {
            return new float[0];
        }
        String[] parts = raw.split(",");
        float[] vector = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            vector[i] = Float.parseFloat(parts[i].trim());
        }
        return vector;
    }

    static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
