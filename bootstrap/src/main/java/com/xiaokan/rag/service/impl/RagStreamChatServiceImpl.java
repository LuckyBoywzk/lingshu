package com.xiaokan.rag.service.impl;

import com.xiaokan.common.UserContext;
import com.xiaokan.rag.dao.entity.ConversationDO;
import com.xiaokan.rag.pipeline.ChatPipeline;
import com.xiaokan.rag.pipeline.ChatPipelineContext;
import com.xiaokan.rag.service.ConversationService;
import com.xiaokan.rag.service.MessageService;
import com.xiaokan.rag.service.RagStreamChatService;
import com.xiaokan.rag.sse.ChatSseSender;
import com.xiaokan.rag.task.GenerationTask;
import com.xiaokan.rag.task.GenerationTaskRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.concurrent.ExecutorService;

/**
 * Rag 流式聊天编排层：请求线程落库 → 提交虚拟线程异步生成。
 *
 * controller 必须立即返回 SseEmitter 才能启动异步响应，因此生成全程
 * 挪到虚拟线程执行；否则请求线程阻塞期间所有 send() 都会被 Spring
 * 缓存为 early send attempts，等 handler 返回后一次性重放（失去流式效果）。
 * 生成的具体流程（meta → 记忆 → 改写 → 意图 → 检索 → 组装 → 流式调用）
 * 由 ChatPipeline 按阶段顺序编排，本类只保留落库与提交职责。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RagStreamChatServiceImpl implements RagStreamChatService {

    private final ChatPipeline chatPipeline;
    private final GenerationTaskRegistry taskRegistry;
    private final ConversationService conversationService;
    private final MessageService messageService;
    private final ExecutorService chatGenerationExecutor;

    @Override
    public void streamChat(String conversationId, Boolean isThinking, String message, SseEmitter sseEmitter) {
        ChatSseSender sender = new ChatSseSender(sseEmitter);

        // ==================== 1. 会话与用户消息落库（同步） ====================
        // 依赖请求线程的 UserContext（ThreadLocal），必须在 handler 返回前做完
        ConversationDO conversation = conversationService.getOrCreateOwned(conversationId);
        boolean isNewConversation = conversationId == null || conversationId.isBlank();
        String messageId = messageService.persistUserMessage(conversation.getId(), message);

        // ==================== 2. 异步生成（虚拟线程） ====================
        chatGenerationExecutor.execute(() ->
                generate(sender, conversation, isNewConversation, messageId, isThinking, message));
    }

    /**
     * 异步生成：构建管道上下文后交由 ChatPipeline 顺序执行各阶段。
     * 阶段失败策略与取消感知均在 ChatPipeline 内处理
     */
    private void generate(ChatSseSender sender, ConversationDO conversation, boolean isNewConversation,
                          String messageId, Boolean isThinking, String message) {
        ChatPipelineContext ctx = ChatPipelineContext.builder()
                .conversation(conversation)
                .newConversation(isNewConversation)
                .messageId(messageId)
                .userMessage(message)
                .isThinking(isThinking)
                .sender(sender)
                .build();
        chatPipeline.execute(ctx);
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
}
