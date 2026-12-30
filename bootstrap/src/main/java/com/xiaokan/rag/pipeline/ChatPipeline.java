package com.xiaokan.rag.pipeline;

import com.xiaokan.error.BaseErrorCode;
import com.xiaokan.rag.sse.ChatEventType;
import com.xiaokan.rag.sse.payload.ErrorEvent;
import com.xiaokan.rag.task.GenerationCanceledException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * chat 请求的管道编排器：按 @Order 顺序执行所有阶段。
 *
 * 终止条件（三者其一）：
 * 1. 必需阶段抛异常 → 发 error 事件并 complete（对应旧 generate() 的兜底行为）
 * 2. 用户取消（task.canceled）→ 静默停止，流式阶段启动后的取消收尾由 ChatStreamHandler 负责；
 *    取消仅在阶段之间检查，阶段内的耗时调用（改写/意图的 LLM 非流式请求）无法中途响应取消
 * 3. 阶段置 terminated（如 meta 发送失败，前端已断开）→ complete 后停止
 *
 * 可选阶段（记忆/改写/意图/系统意图判定/检索）失败只降级跳过，不影响主链路。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatPipeline {

    private final List<ChatPipelineStage> stages;

    public void execute(ChatPipelineContext ctx) {
        try {
            for (ChatPipelineStage stage : stages) {
                if (ctx.isTerminated()) {
                    return;
                }
                if (ctx.getTask() != null && ctx.getTask().isCanceled()) {
                    log.debug("管道阶段前检测到取消，停止执行 conversationId={} stage={}",
                            ctx.getConversationId(), stage.name());
                    return;
                }
                try {
                    stage.execute(ctx);
                } catch (GenerationCanceledException e) {
                    // 用户取消中断了阻塞中的阶段调用：静默停止，不降级也不发 error 事件
                    log.debug("管道阶段因用户取消中断 conversationId={} stage={}",
                            ctx.getConversationId(), stage.name());
                    return;
                } catch (Exception e) {
                    handleStageFailure(ctx, stage, e);
                    // 仅必需阶段失败终止管道；可选阶段失败降级继续下一个阶段
                    if (stage.required()) {
                        return;
                    }
                }
            }
        } catch (Exception e) {
            // 阶段失败处理本身出错的最后兜底，避免虚拟线程静默死亡导致连接悬挂
            log.error("管道编排兜底异常 conversationId={}", ctx.getConversationId(), e);
            ctx.getSender().send(ChatEventType.ERROR, ErrorEvent.builder()
                    .code(BaseErrorCode.SERVICE_ERROR.getCode())
                    .message("生成失败，请稍后重试")
                    .build());
            ctx.getSender().complete();
        }
    }

    /**
     * 失败策略分级：必需阶段发 error 收尾，可选阶段降级跳过
     */
    private void handleStageFailure(ChatPipelineContext ctx, ChatPipelineStage stage, Exception e) {
        if (stage.required()) {
            log.error("必需管道阶段失败 conversationId={} stage={}",
                    ctx.getConversationId(), stage.name(), e);
            ctx.getSender().send(ChatEventType.ERROR, ErrorEvent.builder()
                    .code(BaseErrorCode.SERVICE_ERROR.getCode())
                    .message("生成失败，请稍后重试")
                    .build());
            ctx.getSender().complete();
        } else {
            // 降级继续：缺了记忆/改写/意图/检索，退化为基础问答
            log.warn("可选管道阶段失败，降级跳过 conversationId={} stage={}",
                    ctx.getConversationId(), stage.name(), e);
        }
    }
}
