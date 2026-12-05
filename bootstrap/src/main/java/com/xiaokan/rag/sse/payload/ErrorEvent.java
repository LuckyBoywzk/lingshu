package com.xiaokan.rag.sse.payload;

import lombok.Builder;
import lombok.Getter;

/**
 * error 事件 payload（异常结束时发一次）
 */
@Getter
@Builder
public class ErrorEvent {

    /**
     * 错误码
     */
    private final Integer code;

    /**
     * 错误信息
     */
    private final String message;
}
