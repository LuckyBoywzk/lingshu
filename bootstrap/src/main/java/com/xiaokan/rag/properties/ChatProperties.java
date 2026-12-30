package com.xiaokan.rag.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "rag.chat")
public class ChatProperties {

    /**
     * 厂商标识，对应 LlmProvider 枚举名（deepseek / qwen / siliconflow / none）
     */
    private String provider;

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

    /**
     * 温度
     */
    private Double temperature = 0.5;

    /**
     * 非流式同步调用的整请求超时（秒），作用于改写、意图打分、标题生成等 complete() 场景；
     * 流式调用不适用（由 readTimeout 限制"两次读取之间"的等待）
     */
    private Long completeTimeoutSeconds = 60L;
}
