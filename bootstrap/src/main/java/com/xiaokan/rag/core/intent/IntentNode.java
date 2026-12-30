package com.xiaokan.rag.core.intent;

import com.xiaokan.rag.enums.IntentType;
import lombok.Data;

import java.util.List;

/**
 * 意图节点
 */
@Data
public class IntentNode {
    /**
     * 意图唯一标识（父子关联与识别结果均用它表达，如 kb_qa/chitchat）
     */
    private String intentCode;

    /**
     * 意图类型（0-系统意图/1-知识库意图）
     */
    private IntentType kind;

    /**
     * 意图展示名称
     */
    private String name;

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
     * 子节点
     */
    private List<IntentNode> children;
}
