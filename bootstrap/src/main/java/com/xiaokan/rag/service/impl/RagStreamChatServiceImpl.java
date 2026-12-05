package com.xiaokan.rag.service.impl;

import com.xiaokan.llm.ChatClient;
import com.xiaokan.llm.model.ChatChunk;
import com.xiaokan.llm.model.ChatMessage;
import com.xiaokan.llm.model.ChatRequest;
import com.xiaokan.llm.streaming.ChatStreamListener;
import com.xiaokan.rag.properties.ChatProperties;
import com.xiaokan.rag.service.RagStreamChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

/**
 * Rag 流式聊天：业务编排 + SseEmitter 适配层。
 * 协议细节全部下沉到 llm-client，这里只负责组装请求和转发回调。
 */
@Service
@RequiredArgsConstructor
public class RagStreamChatServiceImpl implements RagStreamChatService {

    private final ChatClient chatClient;
    private final ChatProperties chatProperties;

    @Override
    public void streamChat(String conversationId, Boolean isThinking, String message, SseEmitter sseEmitter) {
        ChatRequest request = ChatRequest.builder()
                .model(chatProperties.getModel())
                .addMessage(ChatMessage.user(message))
                .stream(true)
                .enableThinking(isThinking)
                .temperature(0.5)
                .build();

        chatClient.streamChat(request, new ChatStreamListener() {
            @Override
            public void onChunk(ChatChunk chunk) {
                // 思考内容暂不推给前端，只推正文增量；后续需要分开渲染时再区分事件名
                if (chunk.getContent() == null) {
                    return;
                }
                try {
                    sseEmitter.send(chunk.getContent());
                } catch (IOException e) {
                    // 前端断开连接，结束推送
                    sseEmitter.completeWithError(e);
                }
            }

            @Override
            public void onComplete() {
                sseEmitter.complete();
            }

            @Override
            public void onError(Throwable error) {
                sseEmitter.completeWithError(error);
            }
        });
    }
}