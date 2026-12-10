package com.xiaokan.rag.pipeline.stage;

import com.xiaokan.llm.model.ChatMessage;
import com.xiaokan.rag.pipeline.ChatPipelineContext;
import com.xiaokan.rag.pipeline.ChatPipelineStage;
import com.xiaokan.rag.service.MessageService;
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

    private final MessageService messageService;

    @Override
    public String name() {
        return "memory-load";
    }

    @Override
    public void execute(ChatPipelineContext ctx) {
        log.info("阶段2：加载对话记忆");
        int maxTurnSize = 5;
        List<ChatMessage> memory = messageService.loadMemory(maxTurnSize, ctx.getConversation().getId(),
                ctx.getMessageId());
        ctx.setMemory(memory);
        log.info("已加载 {} 条对话历史", memory.size());
    }
}
