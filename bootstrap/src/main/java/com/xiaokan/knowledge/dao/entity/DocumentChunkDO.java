package com.xiaokan.knowledge.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 构造器说明：@Data @Builder 组合下 Lombok 不再生成无参构造器，
 * 而 MyBatis-Plus 的实体实例化路径（select 映射等）依赖公共无参构造器，因此必须显式补齐
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("t_document_chunk")
public class DocumentChunkDO {

    /**
     * 主键 ID（雪花算法生成）
     */
    @TableId(type = IdType.ASSIGN_ID)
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
    private LocalDateTime createTime;

    /**
     * 删除标志
     */
    @TableLogic
    private Integer deleted;
}
