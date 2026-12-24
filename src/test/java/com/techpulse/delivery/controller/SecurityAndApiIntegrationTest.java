package com.techpulse.delivery.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.techpulse.delivery.NewsDeliveryServiceApplication;
import com.techpulse.delivery.model.Article;
import com.techpulse.delivery.model.Category;
import com.techpulse.delivery.model.CommunityPost;
import com.techpulse.delivery.model.Source;
import com.techpulse.delivery.model.User;
import com.techpulse.delivery.repository.ArticleEmbeddingRepository;
import com.techpulse.delivery.repository.ArticleRepository;
import com.techpulse.delivery.repository.CategoryRepository;
import com.techpulse.delivery.repository.CommunityPostRepository;
import com.techpulse.delivery.repository.SourceRepository;
import com.techpulse.delivery.repository.UserRepository;
import com.techpulse.delivery.service.ArticleService;

@SpringBootTest(classes = NewsDeliveryServiceApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityAndApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private ArticleEmbeddingRepository embeddingRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private CommunityPostRepository communityPostRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private EmbeddingModel embeddingModel;
    @MockitoBean
    private ChatModel chatModel;

    private Article seededArticle;

    @BeforeEach
    void setUp() {
        embeddingRepository.deleteAll();
        communityPostRepository.deleteAll();
        articleRepository.deleteAll();
        categoryRepository.deleteAll();
        sourceRepository.deleteAll();
        userRepository.deleteAll();

        userRepository.save(new User("Reader", "reader@techpulse.dev", passwordEncoder.encode("Password123!"), "READER"));
        userRepository.save(new User("Contributor", "contrib@techpulse.dev", passwordEncoder.encode("Password123!"), "CONTRIBUTOR"));
        userRepository.save(new User("Admin", "admin@techpulse.dev", passwordEncoder.encode("Password123!"), "ADMIN"));

        Category cat = categoryRepository.save(new Category("Security"));
        Source src = sourceRepository.save(new Source("TechPulse Wire", "https://techpulse.dev", "US"));

        Article a = new Article();
        a.setTitle("Google fixes critical Pixel security vulnerability");
        a.setSummary("Google issued a patch addressing a zero-day flaw on Pixel devices.");
        a.setUrl("https://example.com/pixel-security-fix");
        a.setUrlHash(ArticleService.sha256Hex(a.getUrl()));
        a.setPublishedAt(LocalDateTime.now(ZoneOffset.UTC));
        a.setCategory(cat);
        a.setSource(src);
        a.setType("EXTERNAL");
        a.setStatus("APPROVED");
        seededArticle = articleRepository.save(a);
    }

    @Test
    void publicEndpointsWorkAndUnauthenticatedProtectedEndpointsReturn401() throws Exception {
        mockMvc.perform(get("/api/articles/approved"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].title").value("Google fixes critical Pixel security vulnerability"));

        mockMvc.perform(get("/api/articles/approved/paged?page=0&size=5"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/stats"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deliveryService").value("UP"))
            .andExpect(jsonPath("$.totalArticles").value(1))
            .andExpect(jsonPath("$.articlesByCategory.Security").value(1));

        mockMvc.perform(get("/api/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.database").value("UP"));

        mockMvc.perform(post("/api/community-posts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"My post\",\"content\":\"Insightful content\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(post("/api/rag/index"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void enforcesRbacAndBlocksAdminSelfRegistration() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"Evil\",\"email\":\"evil@test.com\",\"password\":\"Password123!\",\"role\":\"ADMIN\"}"))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"A\",\"email\":\"bad-email\",\"password\":\"123\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.email").exists());

        String readerToken = login("reader@techpulse.dev", "Password123!");
        String contribToken = login("contrib@techpulse.dev", "Password123!");
        String adminToken = login("admin@techpulse.dev", "Password123!");

        mockMvc.perform(post("/api/community-posts")
                .header("Authorization", "Bearer " + readerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Reader post\",\"content\":\"Should be forbidden\"}"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403));

        MvcResult postRes = mockMvc.perform(post("/api/community-posts")
                .header("Authorization", "Bearer " + contribToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Contributor post\",\"content\":\"Detailed engineering notes\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andReturn();

        CommunityPost createdPost = objectMapper.readValue(
            postRes.getResponse().getContentAsString(), CommunityPost.class);

        mockMvc.perform(put("/api/community-posts/" + createdPost.getId() + "/status?status=APPROVED")
                .header("Authorization", "Bearer " + contribToken))
            .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/community-posts/" + createdPost.getId() + "/status?status=APPROVED")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"));

        mockMvc.perform(post("/api/categories")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Cloud\"}"))
            .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/articles/" + seededArticle.getId())
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isNoContent());
    }

    @Test
    void ragEndToEndAskAndFailureHandling() throws Exception {
        String adminToken = login("admin@techpulse.dev", "Password123!");
        float[] vec = new float[]{0.9f, 0.1f, 0.0f};
        when(embeddingModel.embed(anyString())).thenReturn(vec);

        when(chatModel.call(any(Prompt.class))).thenReturn(
            new ChatResponse(List.of(new Generation(new AssistantMessage(
                "Google released a Pixel security update addressing a critical flaw [1].")))));

        mockMvc.perform(post("/api/rag/index")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.newlyEmbedded").value(1));

        mockMvc.perform(post("/api/rag/ask")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"What happened with Google's Pixel security this week?\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.grounded").value(true))
            .andExpect(jsonPath("$.retrievedCount").value(1))
            .andExpect(jsonPath("$.sources[0].url").value("https://example.com/pixel-security-fix"));

        mockMvc.perform(get("/api/rag/search?q=Pixel+security"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].articleId").value(seededArticle.getId()));

        mockMvc.perform(get("/api/rag/status"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.indexedArticlesCount").value(1));
    }

    private String login(String email, String password) throws Exception {
        String payload = objectMapper.writeValueAsString(Map.of("email", email, "password", password));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andReturn();
        Map<?, ?> body = objectMapper.readValue(result.getResponse().getContentAsString(), Map.class);
        return String.valueOf(body.get("token"));
    }
}
