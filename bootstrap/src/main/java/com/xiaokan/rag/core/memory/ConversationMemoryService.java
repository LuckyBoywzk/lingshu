package com.xiaokan.rag.core.memory;

import com.xiaokan.llm.model.ChatMessage;

import java.util.List;

/**
 * 对话记忆服务
 */
public interface ConversationMemoryService {

    /**
     * 加载对话历史
     *
     * @param conversationId 会话id
     * @return 消息列表
     */
    List<ChatMessage> load(String conversationId);

    /**
     * 追加消息到对话历史
     *
     * @param conversationId 会话id
     * @param chatMessage 消息
     * @param userId 用户id
     * @return 消息id
     */
    String append(String conversationId, ChatMessage chatMessage, String userId);
}
