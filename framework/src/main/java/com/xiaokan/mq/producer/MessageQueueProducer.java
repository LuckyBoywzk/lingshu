package com.xiaokan.mq.producer;

/**
 * 消息队列生产者接口
 */
public interface MessageQueueProducer {
    void send(String topic, String message);
}
