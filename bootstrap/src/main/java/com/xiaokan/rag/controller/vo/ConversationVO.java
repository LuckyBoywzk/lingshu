package com.xiaokan.rag.controller.vo;

import lombok.Builder;
import lombok.Getter;

/**
 * 会话视图对象
 */
@Getter
@Builder
public class ConversationVO {

    /**
     * 会话 ID
     */
    private final String id;

    /**
     * 会话标题
     */
    private final String title;

    /**
     * 会话状态（generating/finished/stopped/failed）
     */
    private final String status;

    /**
     * 创建时间
     */
    private final String createTime;
}
