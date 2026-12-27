package com.xiaokan.rag.core.intent;

import cn.hutool.core.collection.CollUtil;
import com.xiaokan.rag.core.rewrite.QueryRewriteResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * 意图解析服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IntentResolveService {

    private final Executor intentClassifyExecutor;
    private final IntentClassifier intentClassifier;

    private static final Double INTENT_CLASSIFY_THRESHOLD = 0.35;
    private static final Integer INTENT_CLASSIFY_LIMIT = 3;

    public List<SubQuestionIntent> resolve(QueryRewriteResult queryRewriteResult) {
        if (queryRewriteResult == null) {
            return List.of();
        }
        // 有子问题按子问题逐个识别，没有则退化为改写后的整体查询
        List<String> subQuestionList = CollUtil.isNotEmpty(queryRewriteResult.subQuestions())
                ? queryRewriteResult.subQuestions()
                : List.of(queryRewriteResult.rewriteQuestion());

        List<CompletableFuture<SubQuestionIntent>> tasks = subQuestionList.stream()
                .map(question -> CompletableFuture.supplyAsync(() -> {
                        return new SubQuestionIntent(question, classifyIntents(question));
                    }, intentClassifyExecutor))
                .toList();
        return tasks.stream()
                .map(CompletableFuture::join)
                .toList();
    }

    private List<NodeScore> classifyIntents(String question) {
        List<NodeScore> nodeScores = intentClassifier.classify(question);
        List<NodeScore> retains = nodeScores.stream()
                .filter(nodeScore -> nodeScore.score() > INTENT_CLASSIFY_THRESHOLD)
                .limit(INTENT_CLASSIFY_LIMIT)
                .toList();

        log.info("用户问题：{} 保留意图数：{}", question, retains.size());
        return retains;
    }
}