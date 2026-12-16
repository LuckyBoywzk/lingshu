package com.xiaokan.rag.sse.payload;

import lombok.Builder;
import lombok.Getter;

/**
 * meta 事件 payload（每个连接开场发一次）
 */
@Getter
@Builder
public class MetaEvent {

    /**
     * 会话 ID（新会话由后端生成，前端据此跳转会话页）
     */
    private final String conversationId;
}
