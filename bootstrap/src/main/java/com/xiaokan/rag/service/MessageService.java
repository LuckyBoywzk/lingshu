package com.xiaokan.rag.service;

import com.xiaokan.llm.model.ChatMessage;
import com.xiaokan.rag.dao.entity.MessageDO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface MessageService {

    /**
     * 查询会话的聊天历史，按创建时间正序（需校验会话归属当前登录用户）
     * @param conversationId 会话ID
     * @return 消息实体列表
     */
    List<MessageDO> listByConversation(String conversationId);

    /**
     * 查询当前登录用户对一组消息的反馈（刷新后回显点赞点踩状态用）
     * @param messageIds 消息 ID 集合
     * @return messageId → 反馈类型（1点赞/-1点踩），无反馈的消息不在结果中
     */
    Map<String, Integer> getFeedbackMap(Collection<String> messageIds);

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
     * 消息点赞/取消点赞（再点一次取消；已点踩时自动切换为点赞）
     * @param messageId 消息ID
     */
    void like(String messageId);

    /**
     * 消息点踩/取消点踩（再点一次取消；已点赞时自动切换为点踩）
     * @param messageId 消息ID
     */
    void dislike(String messageId);

    /**
     * 加载对话记忆（截至上一轮的历史，排除当前这条用户消息）
     * @param maxTurnSize 最大轮数
     * @param conversationId 会话ID
     * @param excludeMessageId 当前请求的用户消息 ID，查询时排除
     * @return 对话记忆
     */
    List<ChatMessage> loadMemory(int maxTurnSize, String conversationId, String excludeMessageId);
}
