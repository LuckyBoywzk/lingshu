package com.xiaokan.error;

/**
 * 客户端异常：客户端提交参数或业务规则不满足导致的异常（A 类，业务默认抛这个）
 */
public class ClientException extends AbstractException {

    public ClientException(IErrorCode errorCode) {
        this(null, null, errorCode);
    }

    public ClientException(String message) {
        this(message, null, BaseErrorCode.CLIENT_ERROR);
    }

    public ClientException(String message, IErrorCode errorCode) {
        this(message, null, errorCode);
    }

    public ClientException(String message, Throwable throwable) {
        this(message, throwable, BaseErrorCode.CLIENT_ERROR);
    }

    public ClientException(String message, Throwable throwable, IErrorCode errorCode) {
        super(message, throwable, errorCode);
    }
}