package com.xiaokan.llm.streaming;

import com.xiaokan.llm.model.ChatChunk;

/**
 * 流式回调接口，llm-client 不感知 SseEmitter 等 Web 层类型
 */
public interface ChatStreamListener {

    /**
     * 上游请求已建立，回传取消动作（调用即中断上游 LLM 请求）。
     * 业务层保存该动作即可实现"停止生成"；默认空实现保证既有代码兼容。
     */
    default void onReady(Runnable cancelAction) {
    }

    /**
     * 收到一个增量块
     */
    void onChunk(ChatChunk chunk);

    /**
     * 流正常结束
     */
    void onComplete();

    /**
     * 流异常结束（网络中断、HTTP 非 2xx、响应格式异常等）
     */
    void onError(Throwable error);
}
