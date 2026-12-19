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
@TableName("t_knowledge_base")
public class KnowledgeBaseDO {

    /**
     * 主键 ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /**
     * 知识库名称
     */
    private String name;

    /**
     * 嵌入模型标识
     */
    private String embeddingModel;

    /**
     * Collection 名称
     */
    private String collectionName;

    /**
     * 创建人
     */
    private String createBy;

    /**
     * 更新人
     */
    private String updateBy;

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
