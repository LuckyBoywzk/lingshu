package com.xiaokan.common;

import com.xiaokan.error.ErrorCode;

/**
 * 统一响应结果包装工具类
 */
public final class Results {

    private Results() {
    }

    /**
     * 成功（无数据）
     */
    public static <T> Result<T> success() {
        return success(null);
    }

    /**
     * 成功（携带数据）
     */
    public static <T> Result<T> success(T data) {
        return new Result<>(ErrorCode.SUCCESS.getCode(), ErrorCode.SUCCESS.getMsg(), data);
    }

    /**
     * 成功（自定义提示信息）
     */
    public static <T> Result<T> success(String msg, T data) {
        return new Result<>(ErrorCode.SUCCESS.getCode(), msg, data);
    }

    /**
     * 失败（默认错误）
     */
    public static <T> Result<T> fail() {
        return fail(ErrorCode.INTERNAL_ERROR);
    }

    /**
     * 失败（错误枚举）
     */
    public static <T> Result<T> fail(ErrorCode errorCode) {
        return new Result<>(errorCode.getCode(), errorCode.getMsg(), null);
    }

    /**
     * 失败（错误枚举 + 自定义提示信息）
     */
    public static <T> Result<T> fail(ErrorCode errorCode, String msg) {
        return new Result<>(errorCode.getCode(), msg, null);
    }

    /**
     * 失败（自定义错误码 + 提示信息）
     */
    public static <T> Result<T> fail(Integer code, String msg) {
        return new Result<>(code, msg, null);
    }
}
