package com.xiaokan.rag.sse.payload;

import lombok.Builder;
import lombok.Getter;

/**
 * canceled 事件 payload（取消结束时发一次）
 */
@Getter
@Builder
public class CanceledEvent {

    /**
     * 本次 assistant 回复消息 ID（前端点赞点踩同步用）
     */
    private final String messageId;
}
