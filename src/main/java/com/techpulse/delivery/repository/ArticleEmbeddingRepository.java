package com.techpulse.delivery.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.techpulse.delivery.model.ArticleEmbedding;

@Repository
public interface ArticleEmbeddingRepository extends JpaRepository<ArticleEmbedding, Integer> {

    Optional<ArticleEmbedding> findByArticleId(int articleId);

    List<ArticleEmbedding> findByArticleIdIn(List<Integer> articleIds);

    void deleteByArticleId(int articleId);
}
