package com.xiaokan.rag.service.bo;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ConversationCreateBO {
    /**
     * 会话id
     */
    private String conversationId;
    /**
     * 会话标题
     */
    private String title;
    /**
     * 用户id
     */
    private String userId;
    /**
     * 会话状态（generating/finished/stopped/failed）
     */
    private String status;
    /**
     * 用户问题
     */
    private String question;
}
