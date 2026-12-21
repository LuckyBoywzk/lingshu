package com.xiaokan.error;

import cn.dev33.satoken.exception.NotLoginException;
import com.xiaokan.common.Result;
import com.xiaokan.common.Results;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public Result<?> handleBusinessException(BusinessException e) {
        return Results.fail(e.getCode(), e.getMessage());
    }

    /**
     * 未登录/登录过期：返回 401 业务码，前端据此清除本地登录态并弹出登录弹窗
     */
    @ExceptionHandler(NotLoginException.class)
    public Result<?> handleNotLoginException() {
        return Results.fail(401, "未登录或登录已过期");
    }

    @ExceptionHandler(RuntimeException.class)
    public Result<?> handleRuntimeException() {
        return Results.fail(ErrorCode.INTERNAL_ERROR.getCode(), "系统内部异常");
    }
}
