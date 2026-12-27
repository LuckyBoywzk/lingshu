package com.xiaokan.rag.core.intent;

import java.util.List;

/**
 * 子问题意图
 */
public record SubQuestionIntent(String subQuestion, List<NodeScore> nodeScores) {
}
