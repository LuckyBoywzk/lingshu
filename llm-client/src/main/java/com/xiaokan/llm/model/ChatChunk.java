package com.xiaokan.llm.model;

import lombok.Builder;
import lombok.Getter;

/**
 * 流式返回的增量块
 */
@Getter
@Builder
public class ChatChunk {

    /**
     * 本次增量的正文内容
     */
    private final String content;

    /**
     * 本次增量的思考内容（开启深度思考时才有）
     */
    private final String reasoningContent;

    /**
     * 结束原因，仅最后一个 chunk 携带
     */
    private final FinishReason finishReason;

    /**
     * token 用量，仅最后一个 chunk 携带（需要服务端开启相关配置）
     */
    private final Usage usage;
}
