package com.xiaokan.rag.pipeline.stage;

import com.xiaokan.rag.pipeline.ChatPipelineContext;
import com.xiaokan.rag.pipeline.ChatPipelineStage;
import com.xiaokan.rag.sse.ChatEventType;
import com.xiaokan.rag.sse.payload.MetaEvent;
import com.xiaokan.rag.task.GenerationTask;
import com.xiaokan.rag.task.GenerationTaskRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 阶段 1：发送 meta 事件并注册可取消任务。
 * meta 必须是第一个事件，前端靠 conversationId 跳转会话页。
 * 此刻 emitter 可能尚未初始化，send 会进 Spring 的 early send attempts
 * 并在初始化时重放，顺序不受影响。
 */
@Slf4j
@Order(100)
@Component
@RequiredArgsConstructor
public class MetaEmitStage implements ChatPipelineStage {

    private final GenerationTaskRegistry taskRegistry;

    @Override
    public String name() {
        return "meta-emit";
    }

    @Override
    public boolean required() {
        return true;
    }

    @Override
    public void execute(ChatPipelineContext ctx) {
        log.info("阶段1：发送 meta 事件并注册可取消任务");
        boolean metaSend = ctx.getSender().send(ChatEventType.META, MetaEvent.builder()
                .conversationId(ctx.getConversation().getId())
                .title(ctx.getConversation().getTitle())
                .build());
        if (!metaSend) {
            // 前端开场就断开，没必要再发起 LLM 调用
            ctx.setTerminated(true);
            ctx.getSender().complete();
            return;
        }

        GenerationTask task = new GenerationTask(ctx.getConversation().getId());
        taskRegistry.register(task);
        ctx.setTask(task);
        log.info("已注册可取消任务 {}", task);
    }
}
