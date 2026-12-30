package com.xiaokan.rag.core.intent;

import com.xiaokan.rag.task.Cancelable;

import java.util.List;

/**
 * 意图分类器
 */
public interface IntentClassifier {
    /**
     * 对问题进行意图打分
     *
     * @param question   用户问题
     * @param cancelable 取消探针，用户取消时中断阻塞中的 LLM 调用并抛 GenerationCanceledException
     * @return 意图打分列表
     */
    List<NodeScore> classify(String question, Cancelable cancelable);
}
