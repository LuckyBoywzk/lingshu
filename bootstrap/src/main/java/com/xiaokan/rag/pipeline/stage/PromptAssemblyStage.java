package com.xiaokan.rag.pipeline.stage;

import com.xiaokan.llm.model.ChatMessage;
import com.xiaokan.llm.model.ChatRequest;
import com.xiaokan.rag.enums.AgentPromptType;
import com.xiaokan.rag.pipeline.ChatPipelineContext;
import com.xiaokan.rag.pipeline.ChatPipelineStage;
import com.xiaokan.rag.properties.ChatProperties;
import com.xiaokan.rag.service.AgentPromptService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 阶段 6：组装最终请求（必需阶段）。
 * 拼接系统提示词 + 对话记忆 + 用户查询（有改写结果则用改写结果）生成 ChatRequest。
 * 提示词按 ctx.systemDirect 分叉：系统意图直答用 SYS（无检索上下文），
 * 知识库链路用 KB（检索块后续由 RetrievalStage 产出后拼入）。
 */
@Slf4j
@Order(700)
@Component
@RequiredArgsConstructor
public class PromptAssemblyStage implements ChatPipelineStage {

    private final ChatProperties chatProperties;
    private final AgentPromptService agentPromptService;

    @Override
    public String name() {
        return "prompt-assembly";
    }

    @Override
    public boolean required() {
        return true;
    }

    @Override
    public void execute(ChatPipelineContext ctx) {
        var builder = ChatRequest.builder()
                .model(chatProperties.getModel())
                .stream(true)
                .enableThinking(ctx.getIsThinking())
                .temperature(chatProperties.getTemperature());

        AgentPromptType agentPromptType = ctx.isSystemDirect() ? AgentPromptType.SYS : AgentPromptType.KB;
        builder.addMessage(ChatMessage.system(agentPromptService.load(agentPromptType)));

        // 记忆在前：memory 为 null（记忆阶段降级失败）时自然跳过
        if (ctx.getMemory() != null) {
            for (ChatMessage memoryMessage : ctx.getMemory()) {
                builder.addMessage(memoryMessage);
            }
        }

        // 有改写结果用改写结果，否则用用户原始输入
        String query = ctx.getQueryRewriteResult() != null ? ctx.getQueryRewriteResult().rewriteQuestion() : ctx.getUserMessage();
        builder.addMessage(ChatMessage.user(query));

        ctx.setChatRequest(builder.build());
    }
}
