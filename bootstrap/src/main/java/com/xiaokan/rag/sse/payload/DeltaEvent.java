package com.xiaokan.rag.sse.payload;

import lombok.Builder;
import lombok.Getter;

/**
 * 增量事件 payload，reasoning 和 message 事件共用
 */
@Getter
@Builder
public class DeltaEvent {

    /**
     * 本次增量的文本内容
     */
    private final String content;
}
