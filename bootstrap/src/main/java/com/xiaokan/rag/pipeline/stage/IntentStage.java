package com.xiaokan.rag.pipeline.stage;

import com.xiaokan.rag.core.intent.IntentResolveService;
import com.xiaokan.rag.core.rewrite.QueryRewriteResult;
import com.xiaokan.rag.pipeline.ChatPipelineContext;
import com.xiaokan.rag.pipeline.ChatPipelineStage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 阶段 4：意图识别。
 * 基于改写结果（含子问题拆分）逐问题调用意图分类器打分，产出写入 ctx.intent，
 * 供后续阶段决定是否走知识检索。可选阶段，失败由管道降级跳过。
 */
@Slf4j
@Order(400)
@Component
@RequiredArgsConstructor
public class IntentStage implements ChatPipelineStage {

    private final IntentResolveService intentResolveService;

    @Override
    public String name() {
        return "intent";
    }

    @Override
    public void execute(ChatPipelineContext ctx) {
        // 改写阶段是可选阶段，失败降级跳过后改写结果为空，此时无输入可识别
        QueryRewriteResult rewriteResult = ctx.getQueryRewriteResult();
        if (rewriteResult == null) {
            ctx.setIntent(List.of());
            return;
        }
        ctx.setIntent(intentResolveService.resolve(rewriteResult, ctx.cancelable()));
    }
}
