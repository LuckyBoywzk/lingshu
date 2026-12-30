package com.xiaokan.rag.task;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 一次进行中的生成任务，是取消机制的载体。
 * 注册表以 conversationId 为 key 持有它；取消动作由业务侧注册：
 * llm-client 在流建立后回传（ChatStreamHandler），同步调用在请求发出前注册（改写/意图打分）。
 * 多个取消动作聚合执行：并行调用会注册多个中断动作，不允许互相覆盖。
 */
@RequiredArgsConstructor
public class GenerationTask implements Cancelable {

    @Getter
    private final String conversationId;

    /**
     * 已注册的中断动作（OkHttp call::cancel 等），取消时逐个执行；
     * 已完成请求的 call 再 cancel 是无害 no-op，因此注册后无需显式移除
     */
    private final List<Runnable> cancelActions = new CopyOnWriteArrayList<>();

    /**
     * 是否已被主动取消，业务侧据此区分"用户取消"和"真实错误"
     */
    @Getter
    private volatile boolean canceled;

    @Override
    public boolean canceled() {
        return canceled;
    }

    @Override
    public void onCancel(Runnable cancelAction) {
        if (cancelAction != null) {
            cancelActions.add(cancelAction);
        }
    }

    /**
     * 取消任务：置标志位并中断所有已注册的上游请求
     */
    public void cancel() {
        canceled = true;
        for (Runnable action : cancelActions) {
            action.run();
        }
    }
}
