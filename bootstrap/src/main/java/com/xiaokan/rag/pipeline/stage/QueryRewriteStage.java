package com.xiaokan.rag.pipeline.stage;

import com.xiaokan.rag.pipeline.ChatPipelineContext;
import com.xiaokan.rag.pipeline.ChatPipelineStage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 阶段 3：查询改写 + 子问题分割（骨架占位）。
 * 后续用 LLM 非流式调用实现：结合对话记忆把指代消解、口语化的用户输入
 * 改写为独立完整的查询，必要时拆分为多个子问题，产出写入
 * ctx.rewrittenQuery / ctx.subQuestions。当前为空实现。
 */
@Slf4j
@Order(300)
@Component
public class QueryRewriteStage implements ChatPipelineStage {

    @Override
    public String name() {
        return "query-rewrite";
    }

    @Override
    public void execute(ChatPipelineContext ctx) {
        // TODO: LLM 查询改写与子问题分割，ctx.setRewrittenQuery(...) / ctx.setSubQuestions(...)
    }
}
