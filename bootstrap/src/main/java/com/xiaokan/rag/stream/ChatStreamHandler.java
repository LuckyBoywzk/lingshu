package com.xiaokan.rag.stream;

import com.xiaokan.error.ErrorCode;
import com.xiaokan.llm.model.ChatChunk;
import com.xiaokan.llm.model.Role;
import com.xiaokan.llm.model.Usage;
import com.xiaokan.llm.streaming.ChatStreamListener;
import com.xiaokan.rag.dao.entity.ConversationDO;
import com.xiaokan.rag.dao.entity.MessageDO;
import com.xiaokan.rag.dao.mapper.MessageMapper;
import com.xiaokan.rag.enums.ConversationStatus;
import com.xiaokan.rag.service.ChatTitleGenerator;
import com.xiaokan.rag.service.ConversationService;
import com.xiaokan.rag.sse.ChatEventType;
import com.xiaokan.rag.sse.payload.CanceledEvent;
import com.xiaokan.rag.sse.payload.DeltaEvent;
import com.xiaokan.rag.sse.payload.ErrorEvent;
import com.xiaokan.rag.sse.payload.FinishEvent;
import com.xiaokan.rag.task.ConversationContext;
import com.xiaokan.rag.task.GenerationTaskRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 流式监听器工厂：承接 ChatStreamListener 的全部回调与三种收尾逻辑，
 * 让 RagStreamChatServiceImpl 只保留编排职责。
 * 终态契约：finish / canceled / error 三者之一收尾后再 complete()。
 */
@Component
@RequiredArgsConstructor
public class ChatStreamHandler {

    private final ConversationService conversationService;
    private final MessageMapper messageMapper;
    private final GenerationTaskRegistry taskRegistry;
    private final ChatTitleGenerator titleGenerator;

    /**
     * 每次流式请求调用一次，返回捕获了请求级参数的监听器
     */
    public ChatStreamListener createListener(ChatStreamHandle handle) {
        return new ChatStreamListener() {
            @Override
            public void onReady(Runnable cancelAction) {
                // llm-client 回传上游取消动作，绑定到任务上供 cancel 接口触发
                handle.getTask().setCancelAction(cancelAction);
            }

            @Override
            public void onChunk(ChatChunk chunk) {
                ConversationContext ctx = handle.getContext();
                boolean send = true;
                // 思考增量 → reasoning 事件
                if (chunk.getReasoningContent() != null) {
                    ctx.appendReasoning(chunk.getReasoningContent());
                    send = handle.getSender().send(ChatEventType.REASONING,
                            DeltaEvent.builder().content(chunk.getReasoningContent()).build());
                }
                // 正文增量 → message 事件
                if (chunk.getContent() != null) {
                    ctx.appendAnswer(chunk.getContent());
                    send = handle.getSender().send(ChatEventType.MESSAGE,
                            DeltaEvent.builder().content(chunk.getContent()).build());
                }
                if (chunk.getFinishReason() != null) {
                    ctx.setFinishReason(chunk.getFinishReason());
                }
                if (chunk.getUsage() != null) {
                    ctx.setUsage(chunk.getUsage());
                }
                if (!send) {
                    // 前端断开：中断上游 LLM，走取消收尾
                    handle.getTask().cancel();
                }
            }

            @Override
            public void onComplete() {
                finishNormally(handle);
            }

            @Override
            public void onError(Throwable error) {
                if (handle.getTask().isCanceled()) {
                    finishCanceled(handle);
                } else {
                    finishError(handle, error);
                }
            }
        };
    }

    /**
     * 正常收尾：回复落库 → 标题生成 → 会话状态 → finish 事件 → 清理
     */
    private void finishNormally(ChatStreamHandle handle) {
        ConversationContext ctx = handle.getContext();
        // 用量可能为 null（需要服务端开启相关配置才返回），全部做空值防御
        String finishReason = ctx.getFinishReason() != null ? ctx.getFinishReason().getValue() : null;
        Usage usage = ctx.getUsage();

        // assistant 回复落库
        MessageDO answerMessage = new MessageDO();
        answerMessage.setConversationId(handle.getConversation().getId());
        answerMessage.setRole(Role.ASSISTANT.getValue());
        answerMessage.setContent(ctx.getAnswerText());
        answerMessage.setReasoningContent(ctx.getReasoningText());
        answerMessage.setFinishReason(finishReason);
        answerMessage.setTotalTokens(usage != null ? usage.getTotalTokens() : null);
        answerMessage.setCreateTime(LocalDateTime.now());
        messageMapper.insert(answerMessage);

        // 生成最终标题（仅新会话；生成失败内部退回兜底标题），并更新会话
        ConversationDO conversation = handle.getConversation();
        if (handle.isNewConversation()) {
            conversation.setTitle(titleGenerator.generateTitle(ctx.getAnswerText(), conversation.getTitle()));
        }
        conversation.setStatus(ConversationStatus.FINISHED.getValue());
        conversationService.update(conversation);

        handle.getSender().send(ChatEventType.FINISH, FinishEvent.builder()
                .title(conversation.getTitle())
                .finishReason(finishReason)
                .promptTokens(usage != null ? usage.getPromptTokens() : null)
                .completionTokens(usage != null ? usage.getCompletionTokens() : null)
                .totalTokens(usage != null ? usage.getTotalTokens() : null)
                .build());
        cleanup(handle);
    }

    /**
     * 取消收尾：半截内容落库（结束原因记 stopped）→ 会话状态 → canceled 事件 → 清理
     */
    private void finishCanceled(ChatStreamHandle handle) {
        ConversationContext ctx = handle.getContext();
        ConversationDO conversation = handle.getConversation();
        conversation.setStatus(ConversationStatus.STOPPED.getValue());
        conversationService.update(conversation);

        // 中断时收不到 finish 帧和 usage 帧，finishReason 固定记 stopped，不做 LLM 标题生成
        MessageDO msg = new MessageDO();
        msg.setConversationId(conversation.getId());
        msg.setRole(Role.ASSISTANT.getValue());
        msg.setContent(ctx.getAnswerText());
        msg.setReasoningContent(ctx.getReasoningText());
        msg.setFinishReason("stopped");
        msg.setTotalTokens(ctx.getUsage() != null ? ctx.getUsage().getTotalTokens() : null);
        msg.setCreateTime(LocalDateTime.now());
        messageMapper.insert(msg);

        handle.getSender().send(ChatEventType.CANCELED, CanceledEvent.builder().build());
        cleanup(handle);
    }

    /**
     * 异常收尾：会话状态 → error 事件 → 清理
     */
    private void finishError(ChatStreamHandle handle, Throwable error) {
        ConversationDO conversation = handle.getConversation();
        conversation.setStatus(ConversationStatus.FAILED.getValue());
        conversationService.update(conversation);

        handle.getSender().send(ChatEventType.ERROR, ErrorEvent.builder()
                .code(ErrorCode.INTERNAL_ERROR.getCode())
                .message(error.getMessage())
                .build());
        cleanup(handle);
    }

    /**
     * 清理注册表并关闭连接，三种收尾共用
     */
    private void cleanup(ChatStreamHandle handle) {
        // 用 task 里存的 ID 清理，保证与新会话的注册 key 一致
        taskRegistry.remove(handle.getTask().getConversationId());
        handle.getSender().complete();
    }
}
