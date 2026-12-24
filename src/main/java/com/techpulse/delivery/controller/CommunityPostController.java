package com.techpulse.delivery.controller;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.techpulse.delivery.dto.CommunityPostRequest;
import com.techpulse.delivery.exception.ResourceNotFoundException;
import com.techpulse.delivery.model.CommunityPost;
import com.techpulse.delivery.model.User;
import com.techpulse.delivery.service.CommunityPostService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/community-posts")
@Tag(name = "Community Posts", description = "Community insight submissions and moderation")
public class CommunityPostController {

    private final CommunityPostService communityPostService;

    public CommunityPostController(CommunityPostService communityPostService) {
        this.communityPostService = communityPostService;
    }

    @Operation(summary = "Retrieve approved community posts")
    @GetMapping
    public ResponseEntity<List<CommunityPost>> getApprovedPosts() {
        return ResponseEntity.ok(communityPostService.getApprovedPosts());
    }

    @Operation(summary = "Retrieve approved community posts with pagination and sorting")
    @GetMapping("/paged")
    public ResponseEntity<Page<CommunityPost>> getApprovedPostsPaged(
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(communityPostService.getApprovedPosts(pageable));
    }

    @Operation(summary = "Retrieve a community post by ID")
    @GetMapping("/{id}")
    public ResponseEntity<CommunityPost> getPostById(@PathVariable int id) {
        CommunityPost post = communityPostService.getPostById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Community post not found with id: " + id));
        return ResponseEntity.ok(post);
    }

    @Operation(summary = "Submit a community post for admin approval (Contributor or Admin)")
    @PostMapping
    public ResponseEntity<CommunityPost> submitPost(
            @Valid @RequestBody CommunityPostRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(communityPostService.submitPost(request, user));
    }

    @Operation(summary = "Approve or reject a community post (Admin only)")
    @PutMapping("/{id}/status")
    public ResponseEntity<CommunityPost> updateStatus(
            @PathVariable int id,
            @RequestParam String status) {
        return ResponseEntity.ok(communityPostService.updatePostStatus(id, status));
    }
}
