package com.xiaokan.rag.core.intent;

import com.xiaokan.rag.task.GenerationTask;

import java.util.List;

/**
 * 意图分类器
 */
public interface IntentClassifier {
    /**
     * 对问题进行意图打分
     *
     * @param question 用户问题
     * @param task     本轮生成任务（携带取消信号），实现只读取取消标志/注册中断动作，不得调用 cancel()；
     *                 用户取消时中断阻塞中的 LLM 调用并抛 GenerationCanceledException
     * @return 意图打分列表
     */
    List<NodeScore> classify(String question, GenerationTask task);
}
