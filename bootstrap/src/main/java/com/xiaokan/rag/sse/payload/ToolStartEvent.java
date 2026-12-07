package com.xiaokan.rag.sse.payload;

import lombok.Builder;
import lombok.Getter;

/**
 * tool_start 事件 payload（预留，接入 function calling 后启用）
 */
@Getter
@Builder
public class ToolStartEvent {

    /**
     * 工具调用 ID（LLM 返回的原生 tool_call id，tool_result 靠它配对）
     */
    private final String toolCallId;

    /**
     * 工具名称
     */
    private final String name;

    /**
     * 调用参数（JSON 字符串）
     */
    private final String arguments;

    /**
     * 调用来源（local/mcp 等），前端可用于区分图标展示
     */
    private final String source;
}
