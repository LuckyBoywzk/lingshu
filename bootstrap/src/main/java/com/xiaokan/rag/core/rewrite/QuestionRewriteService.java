package com.xiaokan.rag.core.rewrite;

import com.xiaokan.llm.model.ChatMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class QuestionRewriteService implements QueryRewriteService {

    private final QuestionMappingService questionMappingService;

    @Value("${llm.question.split:false}")
    private boolean questionSplit;

    @Override
    public QueryRewriteResult rewrite(String userMessage, List<ChatMessage> memory) {
        String rewriteQuestion = questionMappingService.rewrite(userMessage);
        return new QueryRewriteResult(rewriteQuestion, QuestionSplitter.split(userMessage));
    }
}
