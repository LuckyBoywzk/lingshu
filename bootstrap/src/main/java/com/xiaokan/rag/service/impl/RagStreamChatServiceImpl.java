package com.xiaokan.rag.service.impl;

import com.xiaokan.common.UserContext;
import com.xiaokan.llm.ChatClient;
import com.xiaokan.llm.model.ChatMessage;
import com.xiaokan.llm.model.ChatRequest;
import com.xiaokan.llm.model.Role;
import com.xiaokan.rag.dao.entity.ConversationDO;
import com.xiaokan.rag.dao.entity.MessageDO;
import com.xiaokan.rag.dao.mapper.MessageMapper;
import com.xiaokan.rag.properties.ChatProperties;
import com.xiaokan.rag.service.ConversationService;
import com.xiaokan.rag.service.RagStreamChatService;
import com.xiaokan.rag.sse.ChatEventType;
import com.xiaokan.rag.sse.ChatSseSender;
import com.xiaokan.rag.sse.payload.MetaEvent;
import com.xiaokan.rag.stream.ChatStreamHandle;
import com.xiaokan.rag.stream.ChatStreamHandler;
import com.xiaokan.rag.task.ConversationContext;
import com.xiaokan.rag.task.GenerationTask;
import com.xiaokan.rag.task.GenerationTaskRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;

/**
 * Rag 流式聊天编排层：落库 → meta → 注册任务 → 委派。
 * 监听器回调与 finish/canceled/error 三种收尾全部在 ChatStreamHandler，
 * 事件协议细节见 ChatEventType。
 */
@Service
@RequiredArgsConstructor
public class RagStreamChatServiceImpl implements RagStreamChatService {

    private final ChatClient chatClient;
    private final ChatProperties chatProperties;
    private final GenerationTaskRegistry taskRegistry;
    private final ConversationService conversationService;
    private final ChatStreamHandler chatStreamHandler;
    private final MessageMapper messageMapper;

    @Override
    public void streamChat(String conversationId, Boolean isThinking, String message, SseEmitter sseEmitter) {
        ChatSseSender sender = new ChatSseSender(sseEmitter);

        // ==================== 1. 会话与用户消息落库 ====================
        ConversationDO conversation = conversationService.getOrCreateOwned(conversationId);
        boolean isNewConversation = conversationId == null || conversationId.isBlank();
        String messageId = persistUserMessage(conversation.getId(), message);

        // ==================== 2. 发 meta 事件 ====================
        // 必须是第一个事件，前端靠 conversationId 跳转会话页
        boolean metaSend = sender.send(ChatEventType.META, MetaEvent.builder()
                .conversationId(conversation.getId())
                .messageId(messageId)
                .title(conversation.getTitle())
                .build());
        if (!metaSend) {
            // 前端开场就断开，没必要再发起 LLM 调用
            sender.complete();
            return;
        }

        // ==================== 3. 注册可取消任务 ====================
        GenerationTask task = new GenerationTask(conversation.getId(), messageId);
        taskRegistry.register(task);

        // ==================== 4. 调用 LLM 流式输出，收尾委派给 handler ====================
        ChatRequest request = ChatRequest.builder()
                .model(chatProperties.getModel())
                .addMessage(ChatMessage.user(message))
                .stream(true)
                .enableThinking(isThinking)
                .temperature(0.5)
                .build();

        ChatStreamHandle handle = new ChatStreamHandle(
                sender, task, new ConversationContext(), conversation, isNewConversation);
        chatClient.streamChat(request, chatStreamHandler.createListener(handle));
    }

    @Override
    public boolean cancel(String conversationId) {
        String userId = UserContext.getUserId();
        // 1. 校验会话存在且归属当前登录用户（防越权取消别人的会话）
        ConversationDO conversationDO = conversationService.get(conversationId);
        if (conversationDO == null) {
            return false;
        }
        if (!userId.equals(conversationDO.getUserId())) {
            return false;
        }
        // 2. taskRegistry.get(conversationId)，为空返回 false（任务已结束，前端需容忍该竞态）
        GenerationTask task = taskRegistry.get(conversationId);
        if (task == null) {
            return false;
        }
        // 3. task.cancel() 后返回 true；生成线程会在 onError 里感知 canceled 标志走优雅收尾
        task.cancel();
        return true;
    }

    /**
     * 用户消息落库，返回回填的消息 ID
     */
    private String persistUserMessage(String conversationId, String message) {
        MessageDO messageDO = new MessageDO();
        messageDO.setConversationId(conversationId);
        messageDO.setRole(Role.USER.getValue());
        messageDO.setContent(message);
        messageDO.setCreateTime(LocalDateTime.now());
        messageMapper.insert(messageDO);
        return messageDO.getId();
    }
}
