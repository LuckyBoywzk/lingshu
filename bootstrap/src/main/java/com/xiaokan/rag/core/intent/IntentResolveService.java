package com.xiaokan.rag.core.intent;

import cn.hutool.core.collection.CollUtil;
import com.xiaokan.rag.core.rewrite.QueryRewriteResult;
import com.xiaokan.rag.enums.IntentType;
import com.xiaokan.rag.task.Cancelable;
import com.xiaokan.rag.task.GenerationCanceledException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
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

    public List<SubQuestionIntent> resolve(QueryRewriteResult queryRewriteResult, Cancelable cancelable) {
        if (queryRewriteResult == null) {
            return List.of();
        }
        // 覆盖"取消发生在阶段开始前"的窗口
        if (cancelable.canceled()) {
            throw new GenerationCanceledException();
        }
        // 有子问题按子问题逐个识别，没有则退化为改写后的整体查询
        List<String> subQuestionList = CollUtil.isNotEmpty(queryRewriteResult.subQuestions())
                ? queryRewriteResult.subQuestions()
                : List.of(queryRewriteResult.rewriteQuestion());

        List<CompletableFuture<SubQuestionIntent>> tasks = subQuestionList.stream()
                .map(question -> CompletableFuture.supplyAsync(() -> {
                    return new SubQuestionIntent(question, classifyIntents(question, cancelable));
                }, intentClassifyExecutor))
                .toList();
        try {
            CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new)).join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof GenerationCanceledException canceled) {
                throw canceled;
            }
            throw e;
        }
        // 取消可能发生在全部 future 正常完成之后，返回前仍需兜底检查
        if (cancelable.canceled()) {
            throw new GenerationCanceledException();
        }
        return tasks.stream()
                .map(CompletableFuture::join)
                .toList();
    }

    private List<NodeScore> classifyIntents(String question, Cancelable cancelable) {
        List<NodeScore> nodeScores = intentClassifier.classify(question, cancelable);
        List<NodeScore> retains = nodeScores.stream()
                .filter(nodeScore -> nodeScore.score() > INTENT_CLASSIFY_THRESHOLD)
                .limit(INTENT_CLASSIFY_LIMIT)
                .toList();

        log.info("用户问题：{} 保留意图数：{}", question, retains.size());
        return retains;
    }

    public boolean isSystemNode(List<NodeScore> nodeScores) {
        return nodeScores.size() == 1
                && nodeScores.getFirst().intentNode().getKind() == IntentType.SYS;
    }
}