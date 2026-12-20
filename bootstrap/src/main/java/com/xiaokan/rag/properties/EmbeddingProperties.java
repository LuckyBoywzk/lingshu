package com.xiaokan.rag.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 向量化（embedding）服务配置，绑定 application.yml 的 {@code rag.embedding.*}
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "rag.embedding")
public class EmbeddingProperties {

    /**
     * OpenAI 风格 /embeddings 端点完整地址
     */
    private String baseUrl;

    /**
     * API key，建议从环境变量注入
     */
    private String apiKey;

    /**
     * 模型标识；知识库级 embedding-model 非空时覆盖此全局默认值
     */
    private String model;

    /**
     * 输出向量维度（全局向量表 t_embedding 固定 1024 维，模型需支持 dimensions 参数降维）
     */
    private Integer dimensions = 1024;

    /**
     * 单次 HTTP 调用携带的文本条数
     */
    private Integer batchSize = 16;
}
