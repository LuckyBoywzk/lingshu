package com.xiaokan.rag.core.rewrite;

import com.xiaokan.llm.model.ChatMessage;
import com.xiaokan.rag.task.Cancelable;

import java.util.List;

/**
 * 查询重写服务
 */
public interface QueryRewriteService {
    /**
     * 重写查询
     *
     * @param userMessage 用户原始问题
     * @param memory      对话历史
     * @param cancelable  取消探针，用户取消时中断阻塞中的 LLM 调用并抛 GenerationCanceledException
     * @return 重写后的查询
     */
    QueryRewriteResult rewrite(String userMessage, List<ChatMessage> memory, Cancelable cancelable);
}
