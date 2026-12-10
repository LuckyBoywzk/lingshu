package com.xiaokan.rag.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.xiaokan.common.UserContext;
import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.llm.model.ChatMessage;
import com.xiaokan.llm.model.Role;
import com.xiaokan.rag.dao.entity.MessageDO;
import com.xiaokan.rag.dao.entity.MessageFeedbackDO;
import com.xiaokan.rag.dao.mapper.MessageFeedbackMapper;
import com.xiaokan.rag.dao.mapper.MessageMapper;
import com.xiaokan.rag.service.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {

    private final MessageMapper messageMapper;
    private final MessageFeedbackMapper messageFeedbackMapper;

    @Override
    public List<MessageDO> listByConversation(String conversationId) {
        return messageMapper.selectList(
                Wrappers.lambdaQuery(MessageDO.class)
                        .eq(MessageDO::getConversationId, conversationId)
                        .orderByAsc(MessageDO::getCreateTime)
        );
    }

    @Override
    public Map<String, Integer> getFeedbackMap(Collection<String> messageIds) {
        if (messageIds.isEmpty()) {
            return Map.of();
        }
        return messageFeedbackMapper.selectList(
                        Wrappers.lambdaQuery(MessageFeedbackDO.class)
                                .eq(MessageFeedbackDO::getUserId, UserContext.getUserId())
                                .in(MessageFeedbackDO::getMessageId, messageIds)
                )
                .stream()
                .collect(Collectors.toMap(MessageFeedbackDO::getMessageId, MessageFeedbackDO::getType));
    }

    @Override
    public String persistUserMessage(String conversationId, String content) {
        MessageDO messageDO = new MessageDO();
        messageDO.setConversationId(conversationId);
        messageDO.setRole(Role.USER.getValue());
        messageDO.setContent(content);
        messageMapper.insert(messageDO);
        return messageDO.getId();
    }

    @Override
    public String persistAssistantMessage(String conversationId, String content, String reasoningContent,
                                          Integer reasoningTime, String finishReason, Integer totalTokens) {
        MessageDO messageDO = new MessageDO();
        messageDO.setConversationId(conversationId);
        messageDO.setRole(Role.ASSISTANT.getValue());
        messageDO.setContent(content);
        messageDO.setReasoningContent(reasoningContent);
        messageDO.setReasoningTime(reasoningTime);
        messageDO.setFinishReason(finishReason);
        messageDO.setTotalTokens(totalTokens);
        messageMapper.insert(messageDO);
        return messageDO.getId();
    }

    @Override
    public void like(String messageId) {
        toggleFeedback(messageId, 1);
    }

    @Override
    public void dislike(String messageId) {
        toggleFeedback(messageId, -1);
    }

    @Override
    public List<ChatMessage> loadMemory(int maxTurnSize, String conversationId, String excludeMessageId) {
        if (maxTurnSize <= 0) {
            return List.of();
        }
        LambdaQueryWrapper<MessageDO> wrapper = Wrappers.lambdaQuery(MessageDO.class)
                .eq(MessageDO::getConversationId, conversationId)
                .orderByDesc(MessageDO::getCreateTime)
                .last("limit " + maxTurnSize * 2);
        if (StringUtils.hasText(excludeMessageId)) {
            // 当前请求的用户消息已由 PromptAssemblyStage 拼入，记忆中排除避免重复
            wrapper.ne(MessageDO::getId, excludeMessageId);
        }
        List<MessageDO> list = messageMapper.selectList(wrapper);

        if (list == null || list.isEmpty()) {
            return List.of();
        }
        List<MessageDO> reversedList = list.reversed();

        return reversedList.stream()
                .map(message -> ChatMessage.of(Role.fromValue(message.getRole()), message.getContent()))
                .collect(Collectors.toList());
    }

    /**
     * 反馈切换：无记录则新增；类型相同视为取消（删除记录）；
     * 类型不同为赞踩互斥切换（更新记录）
     */
    private void toggleFeedback(String messageId, int type) {
        MessageDO messageDO = messageMapper.selectById(messageId);
        if (messageDO == null) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "消息不存在");
        }

        // 同一用户对同一消息仅一条反馈记录（uk_feedback_message_user 唯一索引保证）
        String userId = UserContext.getUserId();
        MessageFeedbackDO existing = messageFeedbackMapper.selectOne(
                Wrappers.lambdaQuery(MessageFeedbackDO.class)
                        .eq(MessageFeedbackDO::getMessageId, messageId)
                        .eq(MessageFeedbackDO::getUserId, userId)
        );
        if (existing == null) {
            MessageFeedbackDO messageFeedbackDO = new MessageFeedbackDO();
            messageFeedbackDO.setMessageId(messageId);
            messageFeedbackDO.setUserId(userId);
            messageFeedbackDO.setType(type);
            messageFeedbackMapper.insert(messageFeedbackDO);
        } else if (existing.getType() == type) {
            // 再点一次取消：删除反馈记录
            messageFeedbackMapper.deleteById(existing.getId());
        } else {
            // 赞踩互斥切换：更新反馈类型
            MessageFeedbackDO update = new MessageFeedbackDO();
            update.setId(existing.getId());
            update.setType(type);
            messageFeedbackMapper.updateById(update);
        }
    }
}
