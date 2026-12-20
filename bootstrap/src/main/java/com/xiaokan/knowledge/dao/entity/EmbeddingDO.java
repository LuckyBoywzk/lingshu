package com.xiaokan.knowledge.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 向量表实体：embedding 列为 pgvector vector(1024)，以字符串字面量（如 "[0.1,0.2,...]"）写入，
 * 依赖 JDBC url 的 stringtype=unspecified 由服务端隐式转型，读取与删除不涉及该列的类型转换
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("t_embedding")
public class EmbeddingDO {

    /**
     * 分块ID（对应 t_document_chunk.id，一对一）
     */
    @TableId(value = "chunk_id", type = IdType.INPUT)
    private String chunkId;

    /**
     * 冗余知识库ID（向量检索按库过滤）
     */
    private String knowledgeBaseId;

    /**
     * 向量（pgvector 字面量字符串，全局统一维度 1024）
     */
    private String embedding;
}
