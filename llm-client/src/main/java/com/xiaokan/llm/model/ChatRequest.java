package com.xiaokan.llm.model;

import lombok.Builder;
import lombok.Getter;
import lombok.Singular;

import java.util.List;

/**
 * 聊天请求参数
 */
@Getter
@Builder
public class ChatRequest {

    /**
     * 模型名称
     */
    private final String model;

    /**
     * 消息列表
     */
    @Singular("addMessage")
    private final List<ChatMessage> messages;

    /**
     * 是否流式返回
     */
    @Builder.Default
    private final boolean stream = true;

    /**
     * 是否开启深度思考（部分模型支持，对应 enable_thinking 字段）
     */
    private final Boolean enableThinking;

    /**
     * 温度
     */
    private final Double temperature;
}
