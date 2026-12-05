package com.xiaokan.rag.sse;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * RAG 流式对话的 SSE 事件类型。
 * 契约：每条连接必须以 FINISH / ERROR / CANCELED 三者之一收尾，
 * 前端只认这三个终态事件判断会话状态，其余情况一律按传输层异常处理。
 */
@Getter
@RequiredArgsConstructor
public enum ChatEventType {

    /**
     * 开场事件，必须是第一个发出的事件：携带会话/消息 ID 和兜底标题，
     * 前端靠 conversationId 跳转会话页
     */
    META("meta"),

    /**
     * 思考内容增量
     */
    REASONING("reasoning"),

    /**
     * 正文内容增量
     */
    MESSAGE("message"),

    /**
     * 工具调用开始（预留，接入 function calling 后启用）
     */
    TOOL_START("tool_start"),

    /**
     * 工具调用结果（预留）
     */
    TOOL_RESULT("tool_result"),

    /**
     * 正常结束（携带最终标题、token 用量）
     */
    FINISH("finish"),

    /**
     * 异常结束
     */
    ERROR("error"),

    /**
     * 取消结束（用户主动停止 / 服务端终止）
     */
    CANCELED("canceled");

    private final String name;
}
