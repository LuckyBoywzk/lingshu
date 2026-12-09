package com.xiaokan.rag.pipeline.stage;

import com.xiaokan.rag.pipeline.ChatPipelineContext;
import com.xiaokan.rag.pipeline.ChatPipelineStage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 阶段 4：意图识别（骨架占位）。
 * 后续用 LLM 非流式调用实现，识别闲聊 / 知识问答 / 追问 / 无关请求等意图，
 * 产出写入 ctx.intent，供后续阶段决定是否走知识检索。当前为空实现。
 */
@Slf4j
@Order(400)
@Component
public class IntentStage implements ChatPipelineStage {

    @Override
    public String name() {
        return "intent";
    }

    @Override
    public void execute(ChatPipelineContext ctx) {
        // TODO: LLM 意图识别，ctx.setIntent(...)
    }
}
