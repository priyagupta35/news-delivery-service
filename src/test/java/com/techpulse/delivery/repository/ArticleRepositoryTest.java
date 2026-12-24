package com.techpulse.delivery.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import com.techpulse.delivery.model.Article;
import com.techpulse.delivery.model.Category;
import com.techpulse.delivery.model.Source;
import com.techpulse.delivery.service.ArticleService;

@DataJpaTest
@ActiveProfiles("test")
class ArticleRepositoryTest {

    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private SourceRepository sourceRepository;

    @Test
    void supportsPaginationAggregationsAndCategoryLookup() {
        Category ai = categoryRepository.save(new Category("AI"));
        Source src = sourceRepository.save(new Source("The Verge", "https://theverge.com", "US"));

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        for (int i = 1; i <= 3; i++) {
            Article a = new Article();
            a.setTitle("Story " + i);
            a.setUrl("https://theverge.com/story-" + i);
            a.setUrlHash(ArticleService.sha256Hex(a.getUrl()));
            a.setPublishedAt(now.minusHours(i));
            a.setCategory(ai);
            a.setSource(src);
            a.setType("EXTERNAL");
            a.setStatus(i <= 2 ? "APPROVED" : "PENDING");
            articleRepository.save(a);
        }

        Page<Article> approvedPage = articleRepository.findByStatus(
            "APPROVED", PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "publishedAt")));

        assertEquals(2L, approvedPage.getTotalElements());
        assertEquals(1, approvedPage.getContent().size());
        assertEquals("Story 1", approvedPage.getContent().get(0).getTitle());

        assertEquals(2L, articleRepository.countByStatus("APPROVED"));
        List<Object[]> byCat = articleRepository.countArticlesByCategory();
        assertEquals("AI", byCat.get(0)[0]);
        assertEquals(3L, ((Number) byCat.get(0)[1]).longValue());

        assertTrue(categoryRepository.existsByNameIgnoreCase("ai"));
        assertTrue(categoryRepository.findFirstByNameIgnoreCase("ai").isPresent());
    }
}
