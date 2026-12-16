package com.xiaokan.rag.pipeline.stage;

import com.xiaokan.llm.model.ChatMessage;
import com.xiaokan.rag.core.memory.ConversationMemoryService;
import com.xiaokan.rag.pipeline.ChatPipelineContext;
import com.xiaokan.rag.pipeline.ChatPipelineStage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 阶段 2：加载对话记忆（骨架占位）。
 * 记忆策略后续设计（如滑动窗口 + 摘要），产出 ChatMessage 列表写入 ctx.memory，
 * 由 PromptAssemblyStage 拼进最终请求。当前为空实现，链路退化为基础问答。
 */
@Slf4j
@Order(200)
@Component
@RequiredArgsConstructor
public class MemoryLoadStage implements ChatPipelineStage {

    private final ConversationMemoryService memoryService;

    @Override
    public String name() {
        return "memory-load";
    }

    /**
     * 本阶段除加载记忆外还负责用户消息落库与会话创建，失败会导致消息丢失，因此为必需阶段
     */
    @Override
    public boolean required() {
        return true;
    }

    @Override
    public void execute(ChatPipelineContext ctx) {
        List<ChatMessage> memory = memoryService.load(ctx.getConversationId());
        memoryService.append(ctx.getConversationId(), ChatMessage.user(ctx.getUserMessage()), ctx.getUserId());
        ctx.setMemory(memory);
    }
}
