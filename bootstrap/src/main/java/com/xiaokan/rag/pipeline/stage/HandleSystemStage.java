package com.xiaokan.rag.pipeline.stage;

import com.xiaokan.rag.core.intent.IntentResolveService;
import com.xiaokan.rag.core.intent.SubQuestionIntent;
import com.xiaokan.rag.pipeline.ChatPipelineContext;
import com.xiaokan.rag.pipeline.ChatPipelineStage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 系统意图判定阶段：位于意图识别（400）之后、知识检索（600）之前，只做决策不负责回答。
 * 改写拆分出的全部子问题均为系统类意图（IntentType.SYS，见 IntentResolveService#isSystemNode）时，
 * 置位 ctx.systemDirect，后续阶段据此分叉：RetrievalStage 跳过检索、
 * PromptAssemblyStage 改用 SYS 提示词，避免无意义的检索开销。
 *
 * 判定策略（宁可误走全链路，不可误跳检索）：
 * - intent 为 null（意图阶段降级失败）或为空（无改写结果）时不判定为系统意图；
 * - 任一子问题非系统意图（含多候选节点）时不判定，放行完整链路。
 *
 * 本阶段为可选阶段：判定失败降级后 systemDirect 保持 false，自然走知识库全链路。
 */
@Slf4j
@Order(500)
@Component
@RequiredArgsConstructor
public class HandleSystemStage implements ChatPipelineStage {

    private final IntentResolveService intentResolveService;

    @Override
    public String name() {
        return "handle-system";
    }

    @Override
    public void execute(ChatPipelineContext ctx) {
        List<SubQuestionIntent> intent = ctx.getIntent();
        // 不可判定时不短路：intent 为 null（意图阶段降级）或为空（无改写结果）都放行完整链路。
        // 注意空流 allMatch 恒为 true，不判空会把"识别失败"误判为系统意图，静默跳过知识检索
        boolean allMatch = intent != null && !intent.isEmpty()
                && intent.stream().allMatch(subIntent -> intentResolveService.isSystemNode(subIntent.nodeScores()));
        if (allMatch) {
            log.info("全部子问题命中系统意图，跳过知识检索 conversationId={}", ctx.getConversationId());
            ctx.setSystemDirect(true);
        }
    }
}
