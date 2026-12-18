package com.xiaokan.knowledge.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "knowledge.doc")
public class KnowledgeProperties {

    /**
     * 默认块大小
     */
    private Integer chunkSize;

    /**
     * 默认重叠度
     */
    private Integer overlap;

    /**
     * 默认可容忍度
     */
    private Integer tolerance;
}
