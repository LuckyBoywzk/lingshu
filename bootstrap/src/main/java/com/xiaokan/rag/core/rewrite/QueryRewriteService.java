package com.xiaokan.rag.core.rewrite;

import com.xiaokan.llm.model.ChatMessage;

import java.util.List;

/**
 * 查询重写服务
 */
public interface QueryRewriteService {
    /**
     * 重写查询
     *
     * @param userMessage 用户原始问题
     * @param memory 对话历史
     * @return 重写后的查询
     */
    QueryRewriteResult rewrite(String userMessage, List<ChatMessage> memory);
}
