package com.xiaokan.config;

import com.xiaokan.llm.ChatClient;
import com.xiaokan.llm.EmbeddingClient;
import com.xiaokan.llm.client.LlmProvider;
import com.xiaokan.llm.client.OpenAiCompatChatClient;
import com.xiaokan.llm.client.OpenAiCompatEmbeddingClient;
import com.xiaokan.rag.properties.ChatProperties;
import com.xiaokan.rag.properties.EmbeddingProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * 大模型客户端配置
 */
@Configuration
public class LlmClientConfig {

    /**
     * 聊天客户端配置
     */
    @Bean
    public ChatClient chatClient(ChatProperties chatProperties) {
        String apiKey = chatProperties.getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("rag.chat.api-key 未配置，请设置环境变量 LLM_API_KEY");
        }
        return new OpenAiCompatChatClient(
                LlmProvider.of(chatProperties.getProvider()),
                chatProperties.getBaseUrl(),
                apiKey,
                Duration.ofSeconds(chatProperties.getCompleteTimeoutSeconds()));
    }

    /**
     * 向量客户端配置
     */
    @Bean
    public EmbeddingClient embeddingClient(EmbeddingProperties embeddingProperties) {
        return new OpenAiCompatEmbeddingClient(
                embeddingProperties.getBaseUrl(),
                embeddingProperties.getApiKey(),
                embeddingProperties.getModel(),
                embeddingProperties.getDimensions()
        );
    }
}