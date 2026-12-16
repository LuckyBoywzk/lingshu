package com.xiaokan.rag.service;

import com.xiaokan.rag.dao.entity.ConversationDO;
import com.xiaokan.rag.service.bo.ConversationCreateBO;

import java.util.List;

public interface ConversationService {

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

    /**
     * 查询当前登录用户的全部会话，按更新时间倒序
     * @return 会话实体列表
     */
    List<ConversationDO> listOwned();

    /**
     * 会话重命名（需校验归属当前登录用户）
     * @param conversationId 会话ID
     * @param title 新标题
     */
    void rename(String conversationId, String title);

    /**
     * 删除会话（需校验归属当前登录用户，逻辑删除）
     * @param conversationId 会话ID
     */
    void delete(String conversationId);

    /**
     * 创建或更新会话
     * @param conversationCreateBO 会话业务对象
     */
    void createOrUpdate(ConversationCreateBO conversationCreateBO);
}
