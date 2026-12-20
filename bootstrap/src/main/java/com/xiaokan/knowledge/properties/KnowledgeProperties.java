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
     * 默认可容忍倍数：最大容忍度 = chunkSize × tolerance，单个结构超此上限时按 chunkSize 强制切分
     */
    private Integer tolerance;

    /**
     * 表格类每块包含的数据行上限
     */
    private Integer rowsPerChunk;
}
