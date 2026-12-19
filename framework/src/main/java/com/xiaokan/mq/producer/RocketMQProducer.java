package com.xiaokan.mq.producer;

import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.mq.MessageWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class RocketMQProducer implements MessageQueueProducer {

    private final RocketMQTemplate rocketMQTemplate;

    @Override
    public void send(String topic, String message) {
        try {
            MessageBuilder<MessageWrapper> msg = MessageBuilder
                    .withPayload(MessageWrapper.builder().message(message).build());
            rocketMQTemplate.syncSend(topic, msg);
        } catch (Exception e) {
            log.error("消息发送失败：{}", e.getMessage());
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), e.getMessage());
        }
    }
}
