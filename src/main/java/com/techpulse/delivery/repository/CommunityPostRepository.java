package com.techpulse.delivery.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.techpulse.delivery.model.CommunityPost;

@Repository
public interface CommunityPostRepository extends JpaRepository<CommunityPost, Integer> {

    List<CommunityPost> findByStatus(String status);

    Page<CommunityPost> findByStatus(String status, Pageable pageable);

    long countByStatus(String status);
}
