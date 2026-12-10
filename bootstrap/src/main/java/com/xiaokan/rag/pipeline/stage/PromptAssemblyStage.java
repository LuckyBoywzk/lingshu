package com.xiaokan.rag.pipeline.stage;

import com.xiaokan.llm.model.ChatMessage;
import com.xiaokan.llm.model.ChatRequest;
import com.xiaokan.rag.pipeline.ChatPipelineContext;
import com.xiaokan.rag.pipeline.ChatPipelineStage;
import com.xiaokan.rag.properties.ChatProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 阶段 6：组装最终请求（必需阶段）。
 * 拼接对话记忆 + 用户查询（有改写结果则用改写结果）生成 ChatRequest；
 * 后续检索块、system prompt 也在此阶段拼入。
 */
@Slf4j
@Order(600)
@Component
@RequiredArgsConstructor
public class PromptAssemblyStage implements ChatPipelineStage {

    private final ChatProperties chatProperties;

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
        log.info("阶段6：组装最终请求");
        var builder = ChatRequest.builder()
                .model(chatProperties.getModel())
                .stream(true)
                .enableThinking(ctx.getIsThinking())
                .temperature(0.5);

        // 记忆在前：骨架阶段 memory 为 null 时自然跳过
        if (ctx.getMemory() != null) {
            for (ChatMessage memoryMessage : ctx.getMemory()) {
                builder.addMessage(memoryMessage);
            }
        }

        // 有改写结果用改写结果，否则用用户原始输入
        String query = ctx.getRewrittenQuery() != null ? ctx.getRewrittenQuery() : ctx.getUserMessage();
        builder.addMessage(ChatMessage.user(query));

        ctx.setChatRequest(builder.build());
        log.info("最终请求：{}", ctx.getChatRequest());
    }
}
