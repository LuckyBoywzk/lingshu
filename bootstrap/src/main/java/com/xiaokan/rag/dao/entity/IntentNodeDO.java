package com.xiaokan.rag.dao.entity;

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
@TableName("t_intent_node")
public class IntentNodeDO {

    /**
     * 主键 ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /**
     * 意图唯一标识（父子关联与识别结果均用它表达，如 kb_qa/chitchat）
     */
    private String intentCode;

    /**
     * 意图类型（0-系统意图/1-知识库意图）
     */
    private Integer kind;

    /**
     * 意图展示名称
     */
    private String name;

    /**
     * 层级（1为根节点，向下递增）
     */
    private Integer level;

    /**
     * 父节点intentCode（根节点为NULL）
     */
    private String parentCode;

    /**
     * 意图语义描述（LLM分类时的判断依据）
     */
    private String description;

    /**
     * 示例问题（JSON数组字符串，LLM分类的few-shot素材）
     */
    private String examples;

    /**
     * 同级排序（越小越靠前）
     */
    private Integer sortOrder;

    /**
     * 是否启用(1启用/0停用，停用不参与意图识别)
     */
    private Integer enabled;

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
