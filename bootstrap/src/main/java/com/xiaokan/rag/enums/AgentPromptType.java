package com.xiaokan.rag.enums;

import lombok.Getter;

/**
 * 智能体提示词类型
 */
@Getter
public enum AgentPromptType {

    SYS(0),
    KB(1);

    private final Integer code;

    AgentPromptType(Integer code) {
        this.code = code;
    }

    /**
     * 根据传入 code 确定提示词类型
     */
    public static AgentPromptType fromValue(Integer code) {
        if (code == null) {
            return null;
        }
        for (AgentPromptType promptType : values()) {
            if (promptType.getCode().equals(code)) {
                return promptType;
            }
        }
        return null;
    }
}
