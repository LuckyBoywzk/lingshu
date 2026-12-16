package com.xiaokan.rag.core.memory;

import com.xiaokan.llm.model.ChatMessage;

import java.util.List;

/**
 * 对话记忆存储接口
 */
public interface ConversationMemoryStore {
    /**
     * 对话记忆加载
     *
     * @param conversationId 会话id
     * @return 对话历史
     */
    List<ChatMessage> loadHistory(String conversationId);

    /**
     * 追加消息到对话记忆
     *
     * @param conversationId 会话id
     * @param chatMessage 消息
     * @return 消息id
     */
    String append(String conversationId, ChatMessage chatMessage, String userId);
}
