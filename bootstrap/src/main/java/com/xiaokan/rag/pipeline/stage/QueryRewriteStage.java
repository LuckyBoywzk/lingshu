package com.xiaokan.rag.pipeline.stage;

import com.xiaokan.rag.core.rewrite.QueryRewriteResult;
import com.xiaokan.rag.core.rewrite.QueryRewriteService;
import com.xiaokan.rag.pipeline.ChatPipelineContext;
import com.xiaokan.rag.pipeline.ChatPipelineStage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 阶段 3：查询改写 + 子问题分割。
 * 结合对话记忆把指代消解、口语化的用户输入改写为独立完整的查询，
 * 必要时拆分为多个子问题，产出写入 ctx.queryRewriteResult。
 * 可选阶段：失败降级跳过后，下游意图识别无输入、组装阶段回退用户原始输入。
 */
@Slf4j
@Order(300)
@Component
@RequiredArgsConstructor
public class QueryRewriteStage implements ChatPipelineStage {

    private final QueryRewriteService queryRewriteService;

    @Override
    public String name() {
        return "query-rewrite";
    }

    @Override
    public void execute(ChatPipelineContext ctx) {
        QueryRewriteResult result = queryRewriteService.rewrite(ctx.getUserMessage(), ctx.getMemory(), ctx.cancelable());
        ctx.setQueryRewriteResult(result);
    }
}
