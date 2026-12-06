package com.xiaokan.rag.service.impl;

import com.xiaokan.common.UserContext;
import com.xiaokan.error.ErrorCode;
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
import com.xiaokan.rag.sse.payload.ErrorEvent;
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
import java.util.concurrent.ExecutorService;

/**
 * Rag 流式聊天编排层：请求线程落库 → 提交虚拟线程异步生成。
 *
 * controller 必须立即返回 SseEmitter 才能启动异步响应，因此生成全程
 * 挪到虚拟线程执行；否则请求线程阻塞期间所有 send() 都会被 Spring
 * 缓存为 early send attempts，等 handler 返回后一次性重放（失去流式效果）。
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
    private final ExecutorService chatGenerationExecutor;

    @Override
    public void streamChat(String conversationId, Boolean isThinking, String message, SseEmitter sseEmitter) {
        ChatSseSender sender = new ChatSseSender(sseEmitter);

        // ==================== 1. 会话与用户消息落库（同步） ====================
        // 依赖请求线程的 UserContext（ThreadLocal），必须在 handler 返回前做完
        ConversationDO conversation = conversationService.getOrCreateOwned(conversationId);
        boolean isNewConversation = conversationId == null || conversationId.isBlank();
        String messageId = persistUserMessage(conversation.getId(), message);

        // ==================== 2. 异步生成（虚拟线程） ====================
        chatGenerationExecutor.execute(() ->
                generate(sender, conversation, isNewConversation, messageId, isThinking, message));
    }

    /**
     * 异步生成全程：meta → 注册可取消任务 → 调用 LLM 流式输出，收尾委派给 handler。
     * 任何未捕获异常兜底发 error 事件，避免虚拟线程静默死亡导致连接悬挂
     */
    private void generate(ChatSseSender sender, ConversationDO conversation, boolean isNewConversation,
                          String messageId, Boolean isThinking, String message) {
        try {
            // meta 必须是第一个事件，前端靠 conversationId 跳转会话页。
            // 此刻 emitter 可能尚未初始化，send 会进 Spring 的 early send attempts 并在初始化时重放，顺序不受影响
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

            GenerationTask task = new GenerationTask(conversation.getId(), messageId);
            taskRegistry.register(task);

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
        } catch (Exception e) {
            sender.send(ChatEventType.ERROR, ErrorEvent.builder()
                    .code(ErrorCode.INTERNAL_ERROR.getCode())
                    .message(e.getMessage())
                    .build());
            sender.complete();
        }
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
