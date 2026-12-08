package com.xiaokan.rag.controller.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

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
     * 思考时间（仅 assistant，单位秒）
     */
    private final Integer reasoningTime;

    /**
     * 结束原因（仅 assistant）
     */
    private final String finishReason;

    /**
     * 当前登录用户的反馈类型（1点赞/-1点踩，未反馈为 null）
     */
    private final Integer feedback;

    /**
     * 创建时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private final LocalDateTime createTime;
}
