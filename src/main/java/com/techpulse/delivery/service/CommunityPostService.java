package com.techpulse.delivery.service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.techpulse.delivery.dto.CommunityPostRequest;
import com.techpulse.delivery.exception.BadRequestException;
import com.techpulse.delivery.exception.ResourceNotFoundException;
import com.techpulse.delivery.model.Category;
import com.techpulse.delivery.model.CommunityPost;
import com.techpulse.delivery.model.User;
import com.techpulse.delivery.repository.CategoryRepository;
import com.techpulse.delivery.repository.CommunityPostRepository;

@Service
public class CommunityPostService {

    private static final Logger logger = LogManager.getLogger(CommunityPostService.class);
    private static final Set<String> VALID_STATUSES = Set.of("PENDING", "APPROVED", "REJECTED");

    private final CommunityPostRepository communityPostRepository;
    private final CategoryRepository categoryRepository;

    public CommunityPostService(
            CommunityPostRepository communityPostRepository,
            CategoryRepository categoryRepository) {
        this.communityPostRepository = communityPostRepository;
        this.categoryRepository = categoryRepository;
    }

    public List<CommunityPost> getApprovedPosts() {
        return communityPostRepository.findByStatus("APPROVED");
    }

    public Page<CommunityPost> getApprovedPosts(Pageable pageable) {
        return communityPostRepository.findByStatus("APPROVED", pageable);
    }

    public Optional<CommunityPost> getPostById(int id) {
        return communityPostRepository.findById(id);
    }

    public CommunityPost submitPost(CommunityPostRequest request, User user) {
        CommunityPost post = new CommunityPost();
        post.setTitle(request.getTitle().trim());
        post.setContent(request.getContent().trim());
        post.setAuthor(user);
        post.setStatus("PENDING");

        Integer categoryId = request.resolveCategoryId();
        if (categoryId != null) {
            Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + categoryId));
            post.setCategory(category);
        }

        CommunityPost saved = communityPostRepository.save(post);
        logger.info("Community post saved with id: {} by user: {} (PENDING)",
            saved.getId(), user != null ? user.getEmail() : "unknown");
        return saved;
    }

    public CommunityPost submitPost(CommunityPost post, User user) {
        post.setAuthor(user);
        post.setStatus("PENDING");
        return communityPostRepository.save(post);
    }

    public CommunityPost updatePostStatus(int id, String status) {
        if (status == null || status.isBlank()) {
            throw new BadRequestException("Status parameter is required");
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if (!VALID_STATUSES.contains(normalized)) {
            throw new BadRequestException("Invalid status. Allowed values: PENDING, APPROVED, REJECTED");
        }

        CommunityPost post = communityPostRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + id));

        post.setStatus(normalized);
        CommunityPost updated = communityPostRepository.save(post);
        logger.info("Community post id: {} status updated to: {}", id, normalized);
        return updated;
    }
}
