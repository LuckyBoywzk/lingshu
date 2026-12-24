package com.xiaokan.error;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import com.xiaokan.common.Result;
import com.xiaokan.common.Results;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.stream.Collectors;

/**
 * 全局异常处理器
 * 统一拦截异常并返回 Result 格式；HTTP 状态一律 200，错误只看 body 中的 code
 * 日志统一带 [请求方法] [URL] 前缀，一眼定位错误发生在哪个接口
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 应用内三类异常，日志策略与 ragent 对齐：
     * 1. 有 cause 说明异常由底层异常引发，cause 自带完整堆栈，直接打 ex + cause 即可定位，不再重复拼帧；
     * 2. 无 cause 的客户端异常是预期内拒绝，一行 warn 足够，堆栈只会淹没真正的故障；
     * 3. 无 cause 的服务端/第三方异常打 error，仅保留抛出点附近 5 帧堆栈
     */
    @ExceptionHandler(AbstractException.class)
    public Result<?> handleAbstractException(HttpServletRequest request,
                                             HttpServletResponse response,
                                             AbstractException e) {
        if (response.isCommitted()) {
            // 响应已提交（如 SSE 流已开始），无法再写 JSON，只记日志不返回
            return null;
        }
        if (e.getCause() != null) {
            log.error("[{}] {} [ex] {}", request.getMethod(), getUrl(request), e, e.getCause());
            return Results.fail(e.getCode(), e.getMessage());
        }
        if (e instanceof ClientException) {
            log.warn("[{}] {} [client] code={} msg={}", request.getMethod(), getUrl(request), e.getCode(), e.getMessage());
            return Results.fail(e.getCode(), e.getMessage());
        }
        StringBuilder stackTraceBuilder = new StringBuilder();
        stackTraceBuilder.append(e.getClass().getName()).append(": ").append(e.getMessage()).append("\n");
        StackTraceElement[] stackTrace = e.getStackTrace();
        for (int i = 0; i < Math.min(5, stackTrace.length); i++) {
            stackTraceBuilder.append("\tat ").append(stackTrace[i]).append("\n");
        }
        log.error("[{}] {} [ex] code={} msg={} \n{}", request.getMethod(), getUrl(request), e.getCode(), e.getMessage(), stackTraceBuilder);
        return Results.fail(e.getCode(), e.getMessage());
    }

    /**
     * 请求体参数校验失败（@Valid）
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<?> handleMethodArgumentNotValidException(HttpServletRequest request,
                                                           MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(MessageSourceResolvable::getDefaultMessage)
                .filter(msg -> msg != null && !msg.isBlank())
                .collect(Collectors.joining(";"));
        String resultMsg = message.isBlank() ? BaseErrorCode.PARAM_INVALID.getMessage() : message;
        log.warn("[{}] {} [param] {}", request.getMethod(), getUrl(request), resultMsg);
        return Results.fail(BaseErrorCode.PARAM_INVALID, resultMsg);
    }

    /**
     * 方法级参数校验失败（@RequestParam / @PathVariable 上的约束注解），不接住会落到兜底分支
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public Result<?> handleMethodValidationException(HttpServletRequest request,
                                                     HandlerMethodValidationException e) {
        String message = e.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream())
                .map(MessageSourceResolvable::getDefaultMessage)
                .filter(msg -> msg != null && !msg.isBlank())
                .findFirst()
                .orElse(BaseErrorCode.PARAM_INVALID.getMessage());
        log.warn("[{}] {} [param] {}", request.getMethod(), getUrl(request), message);
        return Results.fail(BaseErrorCode.PARAM_INVALID, message);
    }

    /**
     * 未登录/登录过期：返回 A010100，前端据此清除本地登录态并弹出登录弹窗
     */
    @ExceptionHandler(NotLoginException.class)
    public Result<?> handleNotLoginException(HttpServletRequest request, NotLoginException e) {
        log.warn("[{}] {} [auth] not-login: {}", request.getMethod(), getUrl(request), e.getMessage());
        return Results.fail(BaseErrorCode.NOT_LOGIN);
    }

    /**
     * 无权限
     */
    @ExceptionHandler({NotPermissionException.class, NotRoleException.class})
    public Result<?> handleNoPermissionException(HttpServletRequest request, Exception e) {
        log.warn("[{}] {} [auth] no-permission: {}", request.getMethod(), getUrl(request), e.getMessage());
        return Results.fail(BaseErrorCode.NO_PERMISSION);
    }

    /**
     * 文件上传大小超限
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result<?> handleMaxUploadSizeExceededException(HttpServletRequest request,
                                                          MaxUploadSizeExceededException e) {
        log.warn("[{}] {} [upload] 文件上传大小超限: {}", request.getMethod(), getUrl(request), e.getMessage());
        return Results.fail(BaseErrorCode.CLIENT_ERROR, "上传文件大小超过限制");
    }

    /**
     * 兜底：全系统唯一允许产生 B000001 的入口
     */
    @ExceptionHandler(Throwable.class)
    public Result<?> defaultErrorHandler(HttpServletRequest request,
                                         HttpServletResponse response,
                                         Throwable throwable) {
        if (response.isCommitted()) {
            return null;
        }
        log.error("[{}] {} [ex] 未捕获异常", request.getMethod(), getUrl(request), throwable);
        return Results.fail(BaseErrorCode.SERVICE_ERROR);
    }

    /**
     * 不带查询串：GET 接口若把用户原文放在 query 参数里，URL 全量打印会把敏感内容刷进日志
     */
    private String getUrl(HttpServletRequest request) {
        return request.getRequestURL().toString();
    }
}
