package com.xiaokan.knowledge.dao.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@TableName(value = "t_document")
public class DocumentDO {

    /**
     * 主键 ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /**
     * 所属知识库 ID
     */
    private String knowledgeBaseId;

    /**
     * 文件名
     */
    private String name;

    /**
     * 存储对象 key（对象存储中的唯一标识）
     */
    private String storageKey;

    /**
     * 文件类型(pdf/md/txt/docx/xlsx/csv)
     */
    private String fileType;

    /**
     * 文件大小（字节）
     */
    private Long fileSize;

    /**
     * 分块配置
     */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private ChunkConfig chunkConfig;

    /**
     * 分块数量（分块完成后回填）
     */
    private Integer chunkCount;

    /**
     * 处理状态(pending/processing/completed/failed)
     */
    private String status;

    /**
     * 失败原因
     */
    private String errorMsg;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 删除标志
     */
    @TableLogic
    private Integer deleted;

    /**
     * 分块配置：块大小 / 重叠度 / 可容忍度
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChunkConfig {

        /**
         * 块大小
         */
        private Integer chunkSize;

        /**
         * 重叠度
         */
        private Integer overlap;

        /**
         * 可容忍度
         */
        private Integer tolerance;
    }
}
