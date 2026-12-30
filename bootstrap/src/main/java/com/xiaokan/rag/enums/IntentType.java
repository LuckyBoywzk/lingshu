package com.xiaokan.rag.enums;

import lombok.Getter;

/**
 * 意图类型
 */
@Getter
public enum IntentType {

    SYS(0),
    KB(1);

    private final Integer code;

    IntentType(Integer code) {
        this.code = code;
    }

    /**
     * 根据传入的值判断意图类型，不存在返回 null
     */
    public static IntentType fromValue(Integer value) {
        if (value == null) {
            return null;
        }
        for (IntentType intentType : values()) {
            if (intentType.getCode().equals(value)) {
                return intentType;
            }
        }
        return null;
    }
}
