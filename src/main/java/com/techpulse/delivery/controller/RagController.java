package com.techpulse.delivery.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.techpulse.delivery.dto.RagAskRequest;
import com.techpulse.delivery.dto.RagAskResponse;
import com.techpulse.delivery.dto.RagIndexResponse;
import com.techpulse.delivery.dto.RagSourceDto;
import com.techpulse.delivery.service.RagService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/rag")
@Tag(name = "AI & RAG", description = "Semantic search, embedding indexing, and grounded question answering")
public class RagController {

    private final RagService ragService;

    public RagController(RagService ragService) {
        this.ragService = ragService;
    }

    @Operation(summary = "Ask a natural-language question answered using grounded TechPulse articles")
    @PostMapping("/ask")
    public ResponseEntity<RagAskResponse> ask(@Valid @RequestBody RagAskRequest request) {
        return ResponseEntity.ok(ragService.askQuestion(request));
    }

    @Operation(summary = "Semantic similarity search across indexed articles")
    @GetMapping("/search")
    public ResponseEntity<List<RagSourceDto>> search(
            @RequestParam("q") String query,
            @RequestParam(value = "topK", required = false) Integer topK) {
        return ResponseEntity.ok(ragService.semanticSearch(query, topK));
    }

    @Operation(summary = "Generate and store embeddings for approved articles (Admin only)")
    @PostMapping("/index")
    public ResponseEntity<RagIndexResponse> index(
            @RequestParam(value = "force", defaultValue = "false") boolean force,
            @RequestParam(value = "limit", required = false) Integer limit) {
        return ResponseEntity.ok(ragService.indexArticles(force, limit));
    }

    @Operation(summary = "RAG subsystem configuration and indexing status")
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status() {
        return ResponseEntity.ok(ragService.getRagStatus());
    }
}
