package com.xiaokan.error;

import lombok.Getter;
import org.springframework.util.StringUtils;

import java.util.Optional;

/**
 * 异常体系抽象基类：客户端异常（A）、服务端异常（B）、第三方服务异常（C）
 * message 为空时回退使用错误码枚举的默认文案
 */
@Getter
public abstract class AbstractException extends RuntimeException {

    public final String code;

    public final String message;

    protected AbstractException(String message, Throwable throwable, IErrorCode errorCode) {
        super(message, throwable);
        this.code = errorCode.getCode();
        this.message = Optional.ofNullable(StringUtils.hasLength(message) ? message : null)
                .orElse(errorCode.getMessage());
    }
}