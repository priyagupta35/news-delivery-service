package com.techpulse.delivery.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class RagAskRequest {

    @NotBlank(message = "Question is required")
    @Size(min = 3, max = 500, message = "Question must be between 3 and 500 characters")
    private String question;

    @Min(value = 1, message = "topK must be at least 1")
    @Max(value = 20, message = "topK must not exceed 20")
    private Integer topK;

    public RagAskRequest() {}

    public RagAskRequest(String question, Integer topK) {
        this.question = question;
        this.topK = topK;
    }

    public String getQuestion() { return question; }
    public void setQuestion(String question) { this.question = question; }

    public Integer getTopK() { return topK; }
    public void setTopK(Integer topK) { this.topK = topK; }
}
