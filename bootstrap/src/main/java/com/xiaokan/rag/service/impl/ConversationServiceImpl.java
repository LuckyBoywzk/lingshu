package com.xiaokan.rag.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.xiaokan.common.UserContext;
import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.rag.dao.entity.ConversationDO;
import com.xiaokan.rag.dao.mapper.ConversationMapper;
import com.xiaokan.rag.service.ChatTitleGenerator;
import com.xiaokan.rag.service.ConversationService;
import com.xiaokan.rag.service.bo.ConversationCreateBO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ConversationServiceImpl implements ConversationService {

    private final ConversationMapper conversationMapper;
    private final ChatTitleGenerator titleGenerator;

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

    @Override
    public void createOrUpdate(ConversationCreateBO conversationCreateBO) {
        String conversationId = conversationCreateBO.getConversationId();
        ConversationDO existing = conversationMapper.selectById(conversationId);
        if (existing == null) {
            String title = titleGenerator.generateTitle(conversationCreateBO.getQuestion(), conversationCreateBO.getTitle());
            // 创建新会话
            ConversationDO record = new ConversationDO();
            record.setId(conversationId);
            record.setTitle(title);
            record.setStatus(conversationCreateBO.getStatus());
            record.setUserId(conversationCreateBO.getUserId());
            conversationMapper.insert(record);
            return;
        }
        // 已有会话：新一轮对话开始，重置状态
        existing.setStatus(conversationCreateBO.getStatus());
        conversationMapper.updateById(existing);
    }
}
