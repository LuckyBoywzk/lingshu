package com.xiaokan.rag.core.rewrite;

import java.util.List;

/**
 * 查询改写结果
 * @param rewriteQuestion 改写后的查询
 * @param subQuestions 子问题列表
 */
public record QueryRewriteResult(String rewriteQuestion, List<String> subQuestions) {
}
