package com.xiaokan.rag.controller.request;

import lombok.Data;

@Data
public class CreateIntentTreeRequest {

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
}
