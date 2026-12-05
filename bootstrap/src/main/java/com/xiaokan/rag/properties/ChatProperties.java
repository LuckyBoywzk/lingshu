package com.xiaokan.rag.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "rag.chat")
public class ChatProperties {

    /**
     * 请求地址
     */
    private String baseUrl;

    /**
     * 模型
     */
    private String model;

    /**
     * API 密钥
     */
    private String apiKey;
}
