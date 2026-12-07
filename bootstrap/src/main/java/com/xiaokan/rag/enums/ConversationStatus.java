package com.xiaokan.rag.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 会话状态，与 t_conversation.status 的取值对应
 */
@Getter
@RequiredArgsConstructor
public enum ConversationStatus {

    /**
     * 生成中
     */
    GENERATING("generating"),

    /**
     * 正常结束
     */
    FINISHED("finished"),

    /**
     * 用户主动停止
     */
    STOPPED("stopped"),

    /**
     * 异常结束
     */
    FAILED("failed");

    private final String value;
}
