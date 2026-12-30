package com.xiaokan.rag.task;

/**
 * 可取消探针：承载一次请求的取消信号与中断动作注册，由管道阶段传入业务层，
 * 使阻塞中的同步 LLM 调用（改写/意图打分）在用户取消后能被立即中断，
 * 而不必等阶段执行完毕后在阶段边界才感知取消。
 */
public interface Cancelable {

    /**
     * 注册中断动作（如 OkHttp call::cancel），取消发生时由取消方执行；
     * 多次注册聚合执行，不允许互相覆盖（并行调用会注册多个动作）
     */
    void onCancel(Runnable cancelAction);

    /**
     * 是否已被取消
     */
    boolean canceled();

    /**
     * 空对象：无可取消任务时使用，全部操作为 no-op
     */
    Cancelable NONE = new Cancelable() {
        @Override
        public void onCancel(Runnable cancelAction) {
        }

        @Override
        public boolean canceled() {
            return false;
        }
    };
}
