package com.xiaokan.rag.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.xiaokan.llm.model.Role;
import com.xiaokan.rag.dao.entity.MessageDO;
import com.xiaokan.rag.dao.mapper.MessageMapper;
import com.xiaokan.rag.service.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {

    private final MessageMapper messageMapper;

    @Override
    public List<MessageDO> listByConversation(String conversationId) {
        return messageMapper.selectList(
                Wrappers.lambdaQuery(MessageDO.class)
                        .eq(MessageDO::getConversationId, conversationId)
                        .orderByAsc(MessageDO::getCreateTime)
        );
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
        // TODO 点赞功能后续实现
    }

    @Override
    public void dislike(String messageId) {
        // TODO 点踩功能后续实现
    }
}
