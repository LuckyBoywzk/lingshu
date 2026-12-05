package com.xiaokan.rag.controller;

import com.xiaokan.rag.service.RagStreamChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Rag 流式聊天控制器
 */
@RestController
@RequiredArgsConstructor
public class RagStreamChatController {

    private final RagStreamChatService ragStreamChatService;

    @GetMapping(value = "/rag/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chat(@RequestParam(required = false) String conversationId,
                           @RequestParam(defaultValue = "false", required = false) Boolean isThinking,
                           String message) {
        // 0L 表示永不超时，长对话（尤其是深度思考）不会被容器掐断
        SseEmitter sseEmitter = new SseEmitter(0L);
        ragStreamChatService.streamChat(conversationId, isThinking, message, sseEmitter);
        return sseEmitter;
    }
}