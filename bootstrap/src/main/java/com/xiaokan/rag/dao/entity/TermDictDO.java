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
@TableName("t_term_dict")
public class TermDictDO {

    /**
     * 主键 ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /**
     * 标准术语（归一化后的目标词）
     */
    private String standardTerm;

    /**
     * 来源词（用户输入中出现的原始词/同义词/缩写/黑话）
     */
    private String source;

    /**
     * 匹配优先级（同一 source 命中多条时按此字段取舍，越大越优先）
     */
    private Integer priority;

    /**
     * 状态(1启用/0停用，停用不参与改写)
     */
    private Integer status;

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
