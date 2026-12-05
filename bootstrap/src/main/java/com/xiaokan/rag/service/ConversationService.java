package com.xiaokan.rag.service;

import com.xiaokan.rag.controller.vo.ConversationVO;
import com.xiaokan.rag.controller.vo.MessageVO;
import com.xiaokan.rag.dao.entity.ConversationDO;
import com.xiaokan.rag.enums.ConversationStatus;

import java.util.List;

public interface ConversationService {

    /**
     * 会话不存在时创建（初始标题固定为"新对话"，finish 收尾时由 LLM 生成最终标题），
     * 存在则校验归属当前登录用户后返回
     *
     * @param conversationId 会话ID，为空表示新建
     * @return 会话实体（新建时含回填的雪花 ID）
     */
    ConversationDO getOrCreateOwned(String conversationId);

    /**
     * 校验会话归属
     * @param conversationId 会话ID
     * @return 会话实体
     */
    ConversationDO get(String conversationId);

    /**
     * 更新会话
     * @param conversationDO 会话实体
     */
    void update(ConversationDO conversationDO);
}
