package com.xiaokan.rag.pipeline.stage;

import com.xiaokan.rag.pipeline.ChatPipelineContext;
import com.xiaokan.rag.pipeline.ChatPipelineStage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 阶段 5：知识库检索（骨架占位）。
 * 后续基于 pgvector 向量检索实现，可结合改写查询与子问题多路召回、
 * 重排序，产出写入 ctx（检索块列表）。当前为空实现。
 */
@Slf4j
@Order(600)
@Component
public class RetrievalStage implements ChatPipelineStage {

    @Override
    public String name() {
        return "retrieval";
    }

    @Override
    public void execute(ChatPipelineContext ctx) {
        // 系统意图直答（HandleSystemStage 置位）跳过检索
        if (ctx.isSystemDirect()) {
            return;
        }
        // TODO: pgvector 向量检索 + 重排序，检索块写入上下文
    }
}
