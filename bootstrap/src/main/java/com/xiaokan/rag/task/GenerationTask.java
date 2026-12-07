package com.xiaokan.rag.task;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

/**
 * 一次进行中的生成任务，是取消机制的载体。
 * 注册表以 conversationId 为 key 持有它；cancelAction 由 llm-client 在流建立后回传。
 */
@RequiredArgsConstructor
public class GenerationTask {

    @Getter
    private final String conversationId;

    @Getter
    private final String messageId;

    /**
     * 上游请求取消动作（OkHttp call.cancel()），由 listener.onReady 回传后设置
     */
    @Setter
    private volatile Runnable cancelAction;

    /**
     * 是否已被主动取消，onError 里据此区分"用户取消"和"真实错误"
     */
    @Getter
    private volatile boolean canceled;

    /**
     * 取消任务：置标志位并中断上游 LLM 请求
     */
    public void cancel() {
        canceled = true;
        Runnable action = cancelAction;
        if (action != null) {
            action.run();
        }
    }
}
