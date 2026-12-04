package com.xiaokan.llm.exception;

/**
 * llm-client 模块统一异常：HTTP 非 2xx、流中断、响应格式异常等。
 * 独立定义，不依赖其他模块的异常体系。
 */
public class LlmException extends RuntimeException {

    public LlmException(String message) {
        super(message);
    }

    public LlmException(String message, Throwable cause) {
        super(message, cause);
    }
}
