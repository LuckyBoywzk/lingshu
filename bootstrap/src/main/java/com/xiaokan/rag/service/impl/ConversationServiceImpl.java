package com.xiaokan.rag.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.xiaokan.common.UserContext;
import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.rag.dao.entity.ConversationDO;
import com.xiaokan.rag.dao.mapper.ConversationMapper;
import com.xiaokan.rag.dao.mapper.MessageMapper;
import com.xiaokan.rag.service.ConversationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ConversationServiceImpl implements ConversationService {

    private final ConversationMapper conversationMapper;
    private final MessageMapper messageMapper;

    @Override
    public ConversationDO getOrCreateOwned(String conversationId) {
        String userId = UserContext.getUserId();
        ConversationDO conversationDO = conversationMapper.selectById(conversationId);
        if (conversationDO == null) {
            ConversationDO newConversationDO = new ConversationDO();
            newConversationDO.setTitle("新对话");
            newConversationDO.setUserId(userId);
            conversationMapper.insert(newConversationDO);
            return newConversationDO;
        }
        String uId = conversationDO.getUserId();
        if (!uId.equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return conversationDO;
    }

    @Override
    public ConversationDO get(String conversationId) {
        return conversationMapper.selectById(conversationId);
    }

    @Override
    public void update(ConversationDO conversationDO) {
        conversationMapper.updateById(conversationDO);
    }

    @Override
    public List<ConversationDO> listOwned() {
        String userId = UserContext.getUserId();

        return conversationMapper.selectList(
                Wrappers.lambdaQuery(ConversationDO.class)
                        .eq(ConversationDO::getUserId, userId)
                        .orderByDesc(ConversationDO::getCreateTime)
        );
    }

    @Override
    public void rename(String conversationId, String title) {
        ConversationDO conversationDO = get(conversationId);
        conversationDO.setTitle(title);
        update(conversationDO);
    }

    @Override
    public void delete(String conversationId) {
        int row = conversationMapper.deleteById(conversationId);
        if (row <= 0) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }
}
