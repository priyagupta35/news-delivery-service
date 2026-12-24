package com.techpulse.delivery.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.techpulse.delivery.model.Article;

@Repository
public interface ArticleRepository extends JpaRepository<Article, Integer> {

    List<Article> findByCategoryId(int categoryId);

    Page<Article> findByCategoryId(int categoryId, Pageable pageable);

    List<Article> findByStatus(String status);

    Page<Article> findByStatus(String status, Pageable pageable);

    Page<Article> findByCategoryIdAndStatus(int categoryId, String status, Pageable pageable);

    long countByStatus(String status);

    boolean existsByUrl(String url);

    boolean existsByUrlHash(String urlHash);

    @Query("SELECT COALESCE(c.name, 'Uncategorized'), COUNT(a) FROM Article a LEFT JOIN a.category c GROUP BY c.name ORDER BY COUNT(a) DESC")
    List<Object[]> countArticlesByCategory();

    @Query("SELECT COALESCE(s.name, 'Unknown'), COUNT(a) FROM Article a LEFT JOIN a.source s GROUP BY s.name ORDER BY COUNT(a) DESC")
    List<Object[]> countArticlesBySource();

    @Query("SELECT a.publishedAt FROM Article a WHERE a.publishedAt IS NOT NULL AND a.publishedAt >= :since ORDER BY a.publishedAt DESC")
    List<LocalDateTime> findPublishedDatesSince(@Param("since") LocalDateTime since);
}
