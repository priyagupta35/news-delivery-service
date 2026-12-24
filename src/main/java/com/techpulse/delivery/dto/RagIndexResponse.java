package com.techpulse.delivery.dto;

public class RagIndexResponse {

    private int totalEligibleArticles;
    private int newlyEmbedded;
    private int skippedUnchanged;
    private int skippedInvalid;
    private int failed;
    private String embeddingModel;
    private String vectorBackend;

    public RagIndexResponse() {}

    public RagIndexResponse(
            int totalEligibleArticles,
            int newlyEmbedded,
            int skippedUnchanged,
            int skippedInvalid,
            int failed,
            String embeddingModel,
            String vectorBackend) {
        this.totalEligibleArticles = totalEligibleArticles;
        this.newlyEmbedded = newlyEmbedded;
        this.skippedUnchanged = skippedUnchanged;
        this.skippedInvalid = skippedInvalid;
        this.failed = failed;
        this.embeddingModel = embeddingModel;
        this.vectorBackend = vectorBackend;
    }

    public int getTotalEligibleArticles() { return totalEligibleArticles; }
    public void setTotalEligibleArticles(int totalEligibleArticles) { this.totalEligibleArticles = totalEligibleArticles; }

    public int getNewlyEmbedded() { return newlyEmbedded; }
    public void setNewlyEmbedded(int newlyEmbedded) { this.newlyEmbedded = newlyEmbedded; }

    public int getSkippedUnchanged() { return skippedUnchanged; }
    public void setSkippedUnchanged(int skippedUnchanged) { this.skippedUnchanged = skippedUnchanged; }

    public int getSkippedInvalid() { return skippedInvalid; }
    public void setSkippedInvalid(int skippedInvalid) { this.skippedInvalid = skippedInvalid; }

    public int getFailed() { return failed; }
    public void setFailed(int failed) { this.failed = failed; }

    public String getEmbeddingModel() { return embeddingModel; }
    public void setEmbeddingModel(String embeddingModel) { this.embeddingModel = embeddingModel; }

    public String getVectorBackend() { return vectorBackend; }
    public void setVectorBackend(String vectorBackend) { this.vectorBackend = vectorBackend; }
}
