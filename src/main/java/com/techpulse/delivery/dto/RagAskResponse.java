package com.techpulse.delivery.dto;

import java.util.List;

public class RagAskResponse {

    private String question;
    private String answer;
    private boolean grounded;
    private String chatModel;
    private String embeddingModel;
    private int retrievedCount;
    private List<RagSourceDto> sources;

    public RagAskResponse() {}

    public RagAskResponse(
            String question,
            String answer,
            boolean grounded,
            String chatModel,
            String embeddingModel,
            int retrievedCount,
            List<RagSourceDto> sources) {
        this.question = question;
        this.answer = answer;
        this.grounded = grounded;
        this.chatModel = chatModel;
        this.embeddingModel = embeddingModel;
        this.retrievedCount = retrievedCount;
        this.sources = sources;
    }

    public String getQuestion() { return question; }
    public void setQuestion(String question) { this.question = question; }

    public String getAnswer() { return answer; }
    public void setAnswer(String answer) { this.answer = answer; }

    public boolean isGrounded() { return grounded; }
    public void setGrounded(boolean grounded) { this.grounded = grounded; }

    public String getChatModel() { return chatModel; }
    public void setChatModel(String chatModel) { this.chatModel = chatModel; }

    public String getEmbeddingModel() { return embeddingModel; }
    public void setEmbeddingModel(String embeddingModel) { this.embeddingModel = embeddingModel; }

    public int getRetrievedCount() { return retrievedCount; }
    public void setRetrievedCount(int retrievedCount) { this.retrievedCount = retrievedCount; }

    public List<RagSourceDto> getSources() { return sources; }
    public void setSources(List<RagSourceDto> sources) { this.sources = sources; }
}
