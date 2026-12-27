package com.xiaokan.rag.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "rag.intent")
public class IntentTypeProperties {

    /**
     * 意图分类器类型（llm=默认LLM分类器 / jev），字符串形式与 @ConditionalOnProperty 的 havingValue 对齐
     */
    private String type;
}
