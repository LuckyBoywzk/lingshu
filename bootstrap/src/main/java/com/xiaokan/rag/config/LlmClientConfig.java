package com.xiaokan.rag.config;

import com.xiaokan.llm.ChatClient;
import com.xiaokan.llm.client.OpenAiCompatChatClient;
import com.xiaokan.rag.properties.ChatProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LlmClientConfig {

    @Bean
    public ChatClient chatClient(ChatProperties chatProperties) {
        return new OpenAiCompatChatClient(chatProperties.getBaseUrl(), chatProperties.getApiKey());
    }
}