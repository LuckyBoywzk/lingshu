package com.xiaokan.rag.task;

/**
 * 用户取消导致执行中阶段被中断时抛出。
 * 与业务失败严格区分：编排器捕获后静默停止（不降级、不发 error 事件），
 * 其他异常仍按 required() 分级处理。
 */
public class GenerationCanceledException extends RuntimeException {

    public GenerationCanceledException() {
        super("生成已被用户取消");
    }

    public GenerationCanceledException(Throwable cause) {
        super("生成已被用户取消", cause);
    }
}
