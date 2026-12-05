package com.xiaokan.rag.controller.vo;

import lombok.Builder;
import lombok.Getter;

/**
 * 消息视图对象
 */
@Getter
@Builder
public class MessageVO {

    /**
     * 消息 ID
     */
    private final String id;

    /**
     * 角色（user/assistant）
     */
    private final String role;

    /**
     * 消息正文
     */
    private final String content;

    /**
     * 思考内容（仅 assistant，开启思考时才有）
     */
    private final String reasoningContent;

    /**
     * 结束原因（仅 assistant）
     */
    private final String finishReason;

    /**
     * 创建时间
     */
    private final String createTime;
}
