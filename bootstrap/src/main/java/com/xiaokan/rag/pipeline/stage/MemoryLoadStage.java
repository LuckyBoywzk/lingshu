package com.xiaokan.rag.pipeline.stage;

import com.xiaokan.rag.pipeline.ChatPipelineContext;
import com.xiaokan.rag.pipeline.ChatPipelineStage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 阶段 2：加载对话记忆（骨架占位）。
 * 记忆策略后续设计（如滑动窗口 + 摘要），产出 ChatMessage 列表写入 ctx.memory，
 * 由 PromptAssemblyStage 拼进最终请求。当前为空实现，链路退化为基础问答。
 */
@Slf4j
@Order(200)
@Component
public class MemoryLoadStage implements ChatPipelineStage {

    @Override
    public String name() {
        return "memory-load";
    }

    @Override
    public void execute(ChatPipelineContext ctx) {
        // TODO: 查询当前会话最近 N 轮消息，组装为 ChatMessage 列表后 ctx.setMemory(...)
    }
}
