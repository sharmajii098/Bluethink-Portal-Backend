package EmployeeManagementSystem.config;

import EmployeeManagementSystem.aiservice.ChatService;
import EmployeeManagementSystem.aiservice.DocumentIngestionService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.server.ResponseStatusException;

@Configuration
public class AiConfig {

    @Bean
    public ChatClient chatClient(ChatClient.Builder builder) {
        return builder.build();
    }

    @Bean
    @ConditionalOnProperty(prefix = "rag", name = "enabled", havingValue = "false", matchIfMissing = true)
    public ChatService fallbackChatService() {
        return query -> "AI chat is disabled because rag.enabled=false. Set rag.enabled=true and configure JINA_API_KEY to enable it.";
    }

    @Bean
    @ConditionalOnProperty(prefix = "rag", name = "enabled", havingValue = "false", matchIfMissing = true)
    public DocumentIngestionService fallbackDocumentIngestionService() {
        return new DocumentIngestionService() {
            @Override
            public int ingestPdf() {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Policy ingestion is disabled.");
            }

            @Override
            public int ingestPdf(Resource resource) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Policy ingestion is disabled.");
            }
        };
    }
}
