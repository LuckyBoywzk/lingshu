package com.xiaokan.rag.sse.payload;

import lombok.Builder;
import lombok.Getter;

/**
 * tool_result 事件 payload（预留，接入 function calling 后启用）
 */
@Getter
@Builder
public class ToolResultEvent {

    /**
     * 工具调用 ID（与 tool_start 配对）
     */
    private final String toolCallId;

    /**
     * 执行结果（JSON 字符串）
     */
    private final String result;

    /**
     * 执行状态（success/error）
     */
    private final String status;

    /**
     * 耗时（毫秒）
     */
    private final Long durationMs;
}
