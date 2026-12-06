package com.xiaokan.rag.controller.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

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
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private final LocalDateTime createTime;
}
