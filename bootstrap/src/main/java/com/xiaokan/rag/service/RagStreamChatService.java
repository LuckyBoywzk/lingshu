package com.xiaokan.rag.service;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface RagStreamChatService {
    /**
     * 流式聊天
     *
     * @param conversationId 会话ID
     * @param isThinking 是否思考
     * @param message 消息
     * @param sseEmitter SseEmitter
     */
    void streamChat(String conversationId, Boolean isThinking, String message, SseEmitter sseEmitter);
}
