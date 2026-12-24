package com.xiaokan.error;

/**
 * 错误码抽象接口，统一 Result 与异常体系对错误码的读取方式
 */
public interface IErrorCode {

    /**
     * 错误码
     */
    String getCode();

    /**
     * 错误信息
     */
    String getMessage();
}
