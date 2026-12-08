package com.xiaokan.rag.sse.payload;

import lombok.Builder;
import lombok.Getter;

/**
 * finish 事件 payload（正常结束时发一次）
 */
@Getter
@Builder
public class FinishEvent {

    /**
     * 结束原因（stop/length）
     */
    private final String finishReason;

    /**
     * 本次 assistant 回复消息 ID（前端点赞点踩同步用）
     */
    private final String messageId;

    /**
     * LLM 生成的最终标题；标题生成失败时与 meta 中的兜底标题相同
     */
    private final String title;

    /**
     * token 用量
     */
    private final Integer promptTokens;
    private final Integer completionTokens;
    private final Integer totalTokens;
}
