package com.xiaokan.rag.core.intent;

import com.xiaokan.rag.task.GenerationTask;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@ConditionalOnProperty(prefix = "rag.intent", name = "type", havingValue = "jev")
public class JevIntentClassifier implements IntentClassifier {
    @Override
    public List<NodeScore> classify(String question, GenerationTask task) {
        return List.of();
    }
}
