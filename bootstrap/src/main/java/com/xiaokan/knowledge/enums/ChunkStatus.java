package com.xiaokan.knowledge.enums;

import lombok.Getter;

/**
 * 分块状态
 */
@Getter
public enum ChunkStatus {

    PENDING("pending", "待处理"),
    PROCESSING("processing", "处理中"),
    COMPLETED("completed", "已完成"),
    FAILED("failed", "失败");

    private final String value;
    private final String description;

    ChunkStatus(String value, String description) {
        this.value = value;
        this.description = description;
    }
}
