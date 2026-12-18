package com.xiaokan.knowledge.controller.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.xiaokan.knowledge.dao.entity.DocumentDO;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class DocumentVO {

    /**
     * 主键 ID
     */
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
    private DocumentDO.ChunkConfig chunkConfig;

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
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;
}
