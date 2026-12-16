package com.xiaokan.rag.service.bo;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ConversationMessageBO {
    /**
     * 会话 ID
     */
    private String conversationId;

    /**
     * 角色（user/assistant）
     */
    private String role;

    /**
     * 消息正文
     */
    private String content;
}
