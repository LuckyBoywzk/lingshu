package com.xiaokan.rag.controller.request;

import lombok.Data;

@Data
public class CreateTermDictRequest {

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
}
