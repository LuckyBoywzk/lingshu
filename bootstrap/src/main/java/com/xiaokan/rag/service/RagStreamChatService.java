package com.xiaokan.rag.service;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface RagStreamChatService {
    /**
     * 流式聊天
     *
     * @param conversationId 会话ID（为空表示新会话，后端创建后通过 meta 事件回传）
     * @param isThinking 是否思考
     * @param message 消息
     * @param sseEmitter SseEmitter
     */
    void streamChat(String conversationId, Boolean isThinking, String message, SseEmitter sseEmitter);

    /**
     * 取消进行中的生成任务（前端"停止生成"）
     *
     * @param conversationId 会话ID
     * @return true 取消成功；false 任务不存在或已结束
     */
    boolean cancel(String conversationId);
}
