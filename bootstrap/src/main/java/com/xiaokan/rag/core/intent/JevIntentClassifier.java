package com.xiaokan.rag.core.intent;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@ConditionalOnProperty(prefix = "rag.intent", name = "type", havingValue = "jev")
public class JevIntentClassifier implements IntentClassifier {
    @Override
    public List<NodeScore> classify(String question) {
        return List.of();
    }
}
