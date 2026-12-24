package com.techpulse.delivery.service;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import com.techpulse.delivery.exception.BadRequestException;
import com.techpulse.delivery.exception.ServiceUnavailableException;
import com.techpulse.delivery.model.Article;

@Service
public class AiSummaryService {

    private static final Logger logger = LogManager.getLogger(AiSummaryService.class);

    private final ChatClient chatClient;

    public AiSummaryService(ObjectProvider<ChatModel> chatModelProvider) {
        ChatModel chatModel = chatModelProvider.getIfAvailable();
        this.chatClient = chatModel != null ? ChatClient.create(chatModel) : null;
    }

    public String summariseArticle(Article article) {
        if (article == null) {
            throw new BadRequestException("Article is required");
        }
        String content = (article.getSummary() != null && !article.getSummary().isBlank())
            ? article.getSummary()
            : article.getTitle();
        return summariseArticle(article.getTitle(), content);
    }

    public String summariseArticle(String title, String content) {
        if (content == null || content.isBlank()) {
            logger.warn("Cannot summarise article with empty content: {}", title);
            return "No content available to summarise.";
        }
        if (chatClient == null) {
            throw new ServiceUnavailableException("AI summarization model is not enabled or configured");
        }

        logger.info("Generating AI summary for article: {}", title);

        String prompt = String.format(
            "Summarise the following technology article in 2 to 3 clear sentences. "
            + "Use only facts present in the title and excerpt below.\n\nTitle: %s\n\nContent: %s",
            title, content);

        try {
            String summary = chatClient.prompt()
                .user(prompt)
                .call()
                .content();

            if (summary == null || summary.isBlank()) {
                throw new ServiceUnavailableException("AI model returned an empty summary");
            }
            logger.info("AI summary generated successfully for: {}", title);
            return summary.trim();
        } catch (ServiceUnavailableException ex) {
            throw ex;
        } catch (Exception e) {
            logger.error("Failed to generate AI summary for article '{}': {}", title, e.getMessage());
            throw new ServiceUnavailableException(
                "AI summary service is currently unavailable. Please try again later.", e);
        }
    }
}
