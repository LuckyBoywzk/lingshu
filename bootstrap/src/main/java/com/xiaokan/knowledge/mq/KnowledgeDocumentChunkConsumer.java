package com.xiaokan.knowledge.mq;

import com.xiaokan.mq.MessageWrapper;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

@Component
@RocketMQMessageListener(
        consumerGroup = "knowledge-document-chunk_cg",
        topic = "knowledge-document-chunk_topic")
public class KnowledgeDocumentChunkConsumer implements RocketMQListener<MessageWrapper> {
    @Override
    public void onMessage(MessageWrapper message) {
        System.out.println("Received message: " + message.getMessage());
    }
}
