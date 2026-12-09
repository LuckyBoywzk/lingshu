package com.xiaokan.rag.pipeline;

/**
 * 管道阶段接口：每个阶段是一个独立 Spring Bean，执行顺序由类上的 @Order 决定。
 * 阶段异常的失败策略由编排器按 required() 分级处理。
 */
public interface ChatPipelineStage {

    /**
     * 阶段名，用于日志定位
     */
    String name();

    /**
     * 执行本阶段：从上下文读取前置产物，处理结果写回上下文
     */
    void execute(ChatPipelineContext ctx);

    /**
     * 是否为必需阶段：true 失败即终止整个管道并发 error 事件；
     * false 失败仅记 warn 降级跳过，管道继续执行
     */
    default boolean required() {
        return false;
    }
}
