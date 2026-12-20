package com.xiaokan.knowledge.controller.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ChunkVO {
    /**
     * 主键 ID（雪花算法生成）
     */
    private String id;

    /**
     * 所属文档 ID
     */
    private String documentId;

    /**
     * 冗余知识库 ID（检索/清理免 join）
     */
    private String knowledgeBaseId;

    /**
     * 块在文档内的序号（从 0 开始，保序）
     */
    private Integer chunkIndex;

    /**
     * 块文本（文档原貌展示文本）
     */
    private String content;

    /**
     * 向量文本（章节前缀 + 检索正文，与展示文本不同，重建向量取此列）
     */
    private String embeddingText;

    /**
     * 块 token 数（可空，向量化阶段回填）
     */
    private Integer tokenCount;

    /**
     * 创建时间（数据库默认值）
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}
