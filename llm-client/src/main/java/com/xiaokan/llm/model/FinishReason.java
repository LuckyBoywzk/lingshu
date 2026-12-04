package com.xiaokan.llm.model;

/**
 * 生成结束原因
 */
public enum FinishReason {

    STOP("stop"),
    LENGTH("length"),
    TOOL_CALLS("tool_calls"),
    CONTENT_FILTER("content_filter"),

    /**
     * 未知 / 未识别的值兜底
     */
    UNKNOWN("");

    private final String value;

    FinishReason(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    /**
     * 容错解析：不同厂商的取值可能不一致，未识别的一律归为 UNKNOWN
     */
    public static FinishReason from(String value) {
        for (FinishReason reason : values()) {
            if (reason.value.equals(value)) {
                return reason;
            }
        }
        return UNKNOWN;
    }
}
