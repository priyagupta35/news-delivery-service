package com.techpulse.delivery.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;

import com.techpulse.delivery.dto.RagAskRequest;
import com.techpulse.delivery.dto.RagAskResponse;
import com.techpulse.delivery.dto.RagIndexResponse;
import com.techpulse.delivery.exception.ServiceUnavailableException;
import com.techpulse.delivery.model.Article;
import com.techpulse.delivery.model.ArticleEmbedding;
import com.techpulse.delivery.model.Category;
import com.techpulse.delivery.model.Source;
import com.techpulse.delivery.repository.ArticleEmbeddingRepository;
import com.techpulse.delivery.repository.ArticleRepository;

@ExtendWith(MockitoExtension.class)
class RagServiceTest {

    @Mock
    private ArticleRepository articleRepository;
    @Mock
    private ArticleEmbeddingRepository embeddingRepository;
    @Mock
    private EmbeddingModel embeddingModel;
    @Mock
    private ChatModel chatModel;
    @Mock
    private ObjectProvider<EmbeddingModel> embeddingProvider;
    @Mock
    private ObjectProvider<ChatModel> chatModelProvider;
    @Mock
    private ObjectProvider<JdbcTemplate> jdbcProvider;

    private RagService ragService;

    @BeforeEach
    void setUp() {
        when(embeddingProvider.getIfAvailable()).thenReturn(embeddingModel);
        when(chatModelProvider.getIfAvailable()).thenReturn(chatModel);
        when(jdbcProvider.getIfAvailable()).thenReturn(null);

        ragService = new RagService(
            articleRepository,
            embeddingRepository,
            embeddingProvider,
            chatModelProvider,
            jdbcProvider,
            true,
            5,
            15,
            0.35,
            false,
            10,
            false,
            "deepseek-r1:1.5b",
            "nomic-embed-text");
    }

    @Test
    void indexArticlesSkipsUnchangedContentAndReusesHash() {
        Article pixel = article(1, "Google releases Pixel security update",
            "Patches zero-day exploit in Pixel phones.", "https://example.com/pixel");
        Article blank = article(2, "   ", "No title", "https://example.com/blank");

        when(articleRepository.findByStatus("APPROVED")).thenReturn(List.of(pixel, blank));

        String docText = ragService.buildDocumentText(pixel);
        String hash = RagService.sha256Hex(docText);

        ArticleEmbedding existing = new ArticleEmbedding();
        existing.setArticleId(1);
        existing.setContentHash(hash);
        existing.setEmbeddingModel("nomic-embed-text");
        existing.setDimensions(3);
        existing.setEmbeddingVector("1.0,0.0,0.0");

        when(embeddingRepository.findByArticleId(1)).thenReturn(Optional.of(existing));

        RagIndexResponse skipResult = ragService.indexArticles(false, null);
        assertEquals(0, skipResult.getNewlyEmbedded());
        assertEquals(1, skipResult.getSkippedUnchanged());
        assertEquals(1, skipResult.getSkippedInvalid());
        verify(embeddingModel, never()).embed(anyString());

        when(embeddingModel.embed(docText)).thenReturn(new float[]{0.9f, 0.1f, 0.0f});
        RagIndexResponse forceResult = ragService.indexArticles(true, null);
        assertEquals(1, forceResult.getNewlyEmbedded());
        verify(embeddingModel, times(1)).embed(docText);
        verify(embeddingRepository, times(1)).save(any(ArticleEmbedding.class));
    }

    @Test
    void askQuestionReturnsGroundedAnswerWithSourceUrls() {
        Article pixel = article(10, "Google patches Pixel security flaw",
            "Emergency Android bulletin addresses baseband bug.", "https://example.com/pixel-fix");
        Article ai = article(11, "New compiler optimization released",
            "GCC speeds up ARM loops.", "https://example.com/gcc");

        ArticleEmbedding embPixel = embedding(10, new float[]{1.0f, 0.0f, 0.0f});
        ArticleEmbedding embAi = embedding(11, new float[]{0.0f, 1.0f, 0.0f});

        when(articleRepository.findByStatus("APPROVED")).thenReturn(List.of(pixel, ai));
        when(embeddingRepository.findByArticleIdIn(anyList())).thenReturn(List.of(embPixel, embAi));
        when(embeddingModel.embed("What happened with Google's Pixel security this week?"))
            .thenReturn(new float[]{0.98f, 0.05f, 0.0f});
        when(articleRepository.findAllById(List.of(10))).thenReturn(List.of(pixel));
        when(chatModel.call(any(Prompt.class))).thenReturn(
            new ChatResponse(List.of(new Generation(new AssistantMessage(
                "Google released an emergency patch for a Pixel baseband security flaw [1].")))));

        RagAskResponse response = ragService.askQuestion(
            new RagAskRequest("What happened with Google's Pixel security this week?", 5));

        assertTrue(response.isGrounded());
        assertEquals(1, response.getRetrievedCount());
        assertEquals("https://example.com/pixel-fix", response.getSources().get(0).getUrl());
        assertTrue(response.getAnswer().contains("Pixel"));
    }

    @Test
    void askQuestionIndicatesUnavailableWhenNoRelevantArticlesMatch() {
        Article unrelated = article(20, "Quantum computing milestone",
            "New qubit stability.", "https://example.com/quantum");
        ArticleEmbedding emb = embedding(20, new float[]{0.0f, 1.0f, 0.0f});

        when(articleRepository.findByStatus("APPROVED")).thenReturn(List.of(unrelated));
        when(embeddingRepository.findByArticleIdIn(anyList())).thenReturn(List.of(emb));
        when(embeddingModel.embed("Pixel security update")).thenReturn(new float[]{1.0f, 0.0f, 0.0f});

        RagAskResponse response = ragService.askQuestion(new RagAskRequest("Pixel security update", 5));

        assertFalse(response.isGrounded());
        assertEquals(0, response.getRetrievedCount());
        assertTrue(response.getSources().isEmpty());
        assertTrue(response.getAnswer().contains("could not find relevant articles"));
    }

    @Test
    void throwsServiceUnavailableWhenOllamaFailsOrIsMissing() {
        when(embeddingModel.embed("Pixel security")).thenThrow(new RuntimeException("Connection refused"));
        assertThrows(ServiceUnavailableException.class,
            () -> ragService.askQuestion(new RagAskRequest("Pixel security", 5)));

        @SuppressWarnings("unchecked")
        ObjectProvider<EmbeddingModel> missingEmbedding = mock(ObjectProvider.class);
        when(missingEmbedding.getIfAvailable()).thenReturn(null);
        RagService disabledService = new RagService(
            articleRepository, embeddingRepository, missingEmbedding, chatModelProvider, jdbcProvider,
            true, 5, 15, 0.35, false, 10, false, "deepseek-r1:1.5b", "nomic-embed-text");
        assertThrows(ServiceUnavailableException.class,
            () -> disabledService.askQuestion(new RagAskRequest("Pixel security", 5)));
    }

    private Article article(int id, String title, String summary, String url) {
        Article a = new Article();
        a.setId(id);
        a.setTitle(title);
        a.setSummary(summary);
        a.setUrl(url);
        a.setStatus("APPROVED");
        a.setType("EXTERNAL");
        a.setPublishedAt(LocalDateTime.of(2026, 12, 19, 10, 0));
        a.setCategory(new Category("Security"));
        a.setSource(new Source("TechCrunch", "https://techcrunch.com", "US"));
        return a;
    }

    private ArticleEmbedding embedding(int articleId, float[] vector) {
        ArticleEmbedding emb = new ArticleEmbedding();
        emb.setArticleId(articleId);
        emb.setContentHash("hash-" + articleId);
        emb.setEmbeddingModel("nomic-embed-text");
        emb.setDimensions(vector.length);
        emb.setEmbeddingVector(RagService.serializeVector(vector));
        return emb;
    }
}
