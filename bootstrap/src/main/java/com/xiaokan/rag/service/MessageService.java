package com.xiaokan.rag.service;

import com.xiaokan.rag.dao.entity.MessageDO;

import java.util.List;

public interface MessageService {

    /**
     * 查询会话的聊天历史，按创建时间正序（需校验会话归属当前登录用户）
     * @param conversationId 会话ID
     * @return 消息实体列表
     */
    List<MessageDO> listByConversation(String conversationId);

    /**
     * 用户消息落库，返回回填的消息 ID（流式聊天同步阶段调用）
     * @param conversationId 会话ID
     * @param content 用户消息正文
     * @return 消息 ID
     */
    String persistUserMessage(String conversationId, String content);

    /**
     * assistant 回复落库（正常收尾 / 取消收尾共用），返回回填的消息 ID
     * @param conversationId 会话ID
     * @param content 回复正文
     * @param reasoningContent 思考内容（可为 null）
     * @param reasoningTime 思考时长（秒，可为 null）
     * @param finishReason 结束原因（stop/length/stopped，可为 null）
     * @param totalTokens token 总用量（可为 null）
     * @return 消息 ID
     */
    String persistAssistantMessage(String conversationId, String content,
                                   String reasoningContent, Integer reasoningTime, String finishReason, Integer totalTokens);

    /**
     * 消息点赞（预留，功能后续实现）
     * @param messageId 消息ID
     */
    void like(String messageId);

    /**
     * 消息点踩（预留，功能后续实现）
     * @param messageId 消息ID
     */
    void dislike(String messageId);
}
