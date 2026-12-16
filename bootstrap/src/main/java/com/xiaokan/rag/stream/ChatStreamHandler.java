package com.xiaokan.rag.stream;

import com.xiaokan.error.ErrorCode;
import com.xiaokan.llm.model.ChatChunk;
import com.xiaokan.llm.model.Usage;
import com.xiaokan.llm.streaming.ChatStreamListener;
import com.xiaokan.rag.dao.entity.ConversationDO;
import com.xiaokan.rag.enums.ConversationStatus;
import com.xiaokan.rag.service.ChatTitleGenerator;
import com.xiaokan.rag.service.ConversationService;
import com.xiaokan.rag.service.MessageService;
import com.xiaokan.rag.sse.ChatEventType;
import com.xiaokan.rag.sse.payload.CanceledEvent;
import com.xiaokan.rag.sse.payload.DeltaEvent;
import com.xiaokan.rag.sse.payload.ErrorEvent;
import com.xiaokan.rag.sse.payload.FinishEvent;
import com.xiaokan.rag.task.ConversationContext;
import com.xiaokan.rag.task.GenerationTaskRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 流式监听器工厂：承接 ChatStreamListener 的全部回调与三种收尾逻辑，
 * 让 RagStreamChatServiceImpl 只保留编排职责。
 * 终态契约：finish / canceled / error 三者之一收尾后再 complete()。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatStreamHandler {

    private final ConversationService conversationService;
    private final MessageService messageService;
    private final GenerationTaskRegistry taskRegistry;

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
                    ctx.markReasoningStart();
                    ctx.appendReasoning(chunk.getReasoningContent());
                    send = sendChunk(handle, ChatEventType.REASONING, chunk.getReasoningContent());
                }
                // 正文增量 → message 事件
                if (chunk.getContent() != null) {
                    ctx.settleReasoningTime();
                    ctx.appendAnswer(chunk.getContent());
                    send = sendChunk(handle, ChatEventType.MESSAGE, chunk.getContent());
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
     * 分段发送增量内容：按码点（而非 char）切分，每段最多 5 个字符，
     * 避免把 emoji 等代理对截成两半产生乱码
     */
    private boolean sendChunk(ChatStreamHandle handle, ChatEventType chatEventType, String content) {
        StringBuilder dataBuffer = new StringBuilder();
        int idx = 0;
        int count = 0;
        while (idx < content.length()) {
            int codePoint = content.codePointAt(idx);
            dataBuffer.appendCodePoint(codePoint);
            idx += Character.charCount(codePoint);
            count++;
            if (count >= 5) {
                // 断连即停：不再发送剩余分段，返回 false 交给调用方中断上游
                if (!handle.getSender().send(chatEventType, DeltaEvent.builder().content(dataBuffer.toString()).build())) {
                    return false;
                }
                dataBuffer.setLength(0);
                count = 0;
            }
        }
        if (!dataBuffer.isEmpty()) {
            return handle.getSender().send(chatEventType, DeltaEvent.builder().content(dataBuffer.toString()).build());
        }
        return true;
    }

    /**
     * 正常收尾：回复落库 → 标题生成 → 会话状态 → finish 事件 → 清理
     */
    private void finishNormally(ChatStreamHandle handle) {
        ConversationContext ctx = handle.getContext();
        // 用量可能为 null（需要服务端开启相关配置才返回），全部做空值防御
        String finishReason = ctx.getFinishReason() != null ? ctx.getFinishReason().getValue() : null;
        Usage usage = ctx.getUsage();

        // assistant 回复落库，消息 ID 随 finish 事件回传前端（点赞点踩同步用）
        String messageId = messageService.persistAssistantMessage(
                handle.getConversationId(),
                ctx.getAnswerText(),
                ctx.getReasoningText(),
                ctx.getReasoningTime(),
                finishReason,
                usage != null ? usage.getTotalTokens() : null);

        // 生成最终标题（仅新会话；生成失败内部退回兜底标题），并更新会话
        String conversationId = handle.getConversationId();
        ConversationDO conversation = getConversationDO(conversationId);
        conversation.setStatus(ConversationStatus.FINISHED.getValue());
        conversationService.update(conversation);

        handle.getSender().send(ChatEventType.FINISH, FinishEvent.builder()
                .title(conversation.getTitle())
                .finishReason(finishReason)
                .messageId(messageId)
                .promptTokens(usage != null ? usage.getPromptTokens() : null)
                .completionTokens(usage != null ? usage.getCompletionTokens() : null)
                .totalTokens(usage != null ? usage.getTotalTokens() : null)
                .build());
        cleanup(handle);
    }

    private ConversationDO getConversationDO(String conversationId) {
        return conversationService.get(conversationId);
    }

    /**
     * 取消收尾：半截内容落库（结束原因记 stopped）→ 会话状态 → canceled 事件 → 清理
     */
    private void finishCanceled(ChatStreamHandle handle) {
        ConversationContext ctx = handle.getContext();
        String conversationId = handle.getConversationId();
        ConversationDO conversation = getConversationDO(conversationId);
        conversation.setStatus(ConversationStatus.STOPPED.getValue());
        conversationService.update(conversation);

        // 中断时收不到 finish 帧和 usage 帧，finishReason 固定记 stopped，不做 LLM 标题生成
        // 若取消发生在思考阶段（从未收到正文增量），此处兜底结算思考耗时
        ctx.settleReasoningTime();
        String messageId = messageService.persistAssistantMessage(
                conversation.getId(),
                ctx.getAnswerText(),
                ctx.getReasoningText(),
                ctx.getReasoningTime(),
                "stopped",
                ctx.getUsage() != null ? ctx.getUsage().getTotalTokens() : null);

        handle.getSender().send(ChatEventType.CANCELED, CanceledEvent.builder()
                .messageId(messageId)
                .build());
        cleanup(handle);
    }

    /**
     * 异常收尾：完整异常仅落后端日志，前端只提示简短文案（避免暴露堆栈/SQL 等内部细节）
     */
    private void finishError(ChatStreamHandle handle, Throwable error) {
        log.error("流式生成异常 conversationId={}", handle.getConversationId(), error);
        String conversationId = handle.getConversationId();
        ConversationDO conversation = getConversationDO(conversationId);
        conversation.setStatus(ConversationStatus.FAILED.getValue());
        conversationService.update(conversation);

        handle.getSender().send(ChatEventType.ERROR, ErrorEvent.builder()
                .code(ErrorCode.INTERNAL_ERROR.getCode())
                .message("生成失败，请稍后重试")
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
