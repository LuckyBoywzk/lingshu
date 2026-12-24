package com.xiaokan.error;

import lombok.Getter;

/**
 * 统一错误码定义
 *
 * <p>
 * 格式：字母(1位) + 数字(6位)，固定按 模块(2位) + 子模块(2位) + 序号(2位) 分段解析：
 * <ul>
 *   <li>A 类错误：用户端错误（Client Error）</li>
 *   <li>B 类错误：系统执行错误（Service Error），仅允许 GlobalExceptionHandler 兜底产生</li>
 *   <li>C 类错误：第三方服务错误（Remote Error）</li>
 * </ul>
 * </p>
 *
 * <p>
 * 使用约定：
 * <ul>
 *   <li>业务代码默认抛 ClientException(msg) 落 A000001 宏观兜底，不逐个造码</li>
 *   <li>只有前端需要编程化处理的错误（跳登录、权限等）才占用具体子模块号段</li>
 *   <li>新业务域启用新模块号（0x）前先登记；错误码分配后不可复用、不可变更语义</li>
 * </ul>
 * </p>
 */
@Getter
public enum BaseErrorCode implements IErrorCode {
    /**
     * 成功
     */
    SUCCESS("0", "操作成功"),

    // ========== A 类：用户端错误 ==========

    /**
     * 一级宏观错误码：用户端错误（业务默认兜底）
     */
    CLIENT_ERROR("A000001", "用户端错误"),

    /**
     * 通用：请求参数校验失败
     */
    PARAM_INVALID("A000100", "请求参数校验失败"),

    /**
     * 用户/认证域（01）
     */
    USER_ERROR("A010000", "用户认证错误"),

    /**
     * 用户/认证域：未登录或登录过期（前端据此清除登录态并弹出登录框）
     */
    NOT_LOGIN("A010100", "未登录或登录已过期"),

    /**
     * 用户/认证域：权限不足
     */
    NO_PERMISSION("A010200", "权限不足"),

    /**
     * 知识库域（02）
     */
    KNOWLEDGE_ERROR("A020000", "知识库错误"),

    /**
     * 会话/消息域（03）
     */
    CONVERSATION_ERROR("A030000", "会话消息错误"),

    /**
     * 文件/解析域（04）
     */
    FILE_ERROR("A040000", "文件解析错误"),

    // ========== B 类：系统执行错误 ==========

    /**
     * 一级宏观错误码：系统执行出错（仅允许兜底处理器产生）
     */
    SERVICE_ERROR("B000001", "系统执行出错"),

    // ========== C 类：第三方服务错误 ==========

    /**
     * 一级宏观错误码：调用第三方服务出错
     */
    REMOTE_ERROR("C000001", "调用第三方服务出错");

    private final String code;

    private final String message;

    BaseErrorCode(String code, String message) {
        this.code = code;
        this.message = message;
    }
}
