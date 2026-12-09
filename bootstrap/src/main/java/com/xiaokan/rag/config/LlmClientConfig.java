package com.xiaokan.rag.config;

import com.xiaokan.llm.ChatClient;
import com.xiaokan.llm.client.LlmProvider;
import com.xiaokan.llm.client.OpenAiCompatChatClient;
import com.xiaokan.rag.properties.ChatProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LlmClientConfig {

    @Bean
    public ChatClient chatClient(ChatProperties chatProperties) {
        String apiKey = chatProperties.getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("rag.chat.api-key 未配置，请设置环境变量 LLM_API_KEY");
        }
        return new OpenAiCompatChatClient(
                LlmProvider.of(chatProperties.getProvider()),
                chatProperties.getBaseUrl(),
                apiKey);
    }
}