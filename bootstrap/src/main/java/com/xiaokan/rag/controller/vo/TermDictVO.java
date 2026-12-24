package com.xiaokan.rag.controller.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TermDictVO {

    /**
     * 主键 ID
     */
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
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;
}
