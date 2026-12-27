package com.xiaokan.rag.core.intent;

import java.util.List;

/**
 * 意图分类器
 */
public interface IntentClassifier {
    /**
     * 对问题进行意图打分
     *
     * @param question 用户问题
     * @return 意图打分列表
     */
    List<NodeScore> classify(String question);
}
