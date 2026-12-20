package com.xiaokan.knowledge.dao.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 构造器说明：@Data @Builder 组合下 Lombok 不再生成无参构造器，
 * 而 MyBatis-Plus 的实体实例化路径（select 映射、@TableLogic+fill 触发的实体删除、
 * MetaObjectHandler 填充）都依赖公共无参构造器，因此必须显式补齐；
 * @AllArgsConstructor 供 @Builder 复用，builder() 用法不受影响。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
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
     * 分块配置（jsonb 原文：{"chunkSize":块大小,"overlap":重叠度,"tolerance":可容忍倍数}，
     * 最大容忍度 = chunkSize × tolerance，分块处理时按需解析，避免 JSON TypeHandler 与构造器自动映射的类型问题）
     */
    private String chunkConfig;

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
}
