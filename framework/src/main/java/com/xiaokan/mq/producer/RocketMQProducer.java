package com.xiaokan.mq.producer;

import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.mq.MessageWrapper;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.stereotype.Service;

/**
 * RocketMQ 消息生产者
 * <p>
 * payload 显式序列化为 JSON 字符串后发送：rocketmq-spring 的 POJO 转换路径依赖 composite
 * converter 的黑盒行为（Spring Framework 7 下 MappingJackson2MessageConverter 对 POJO payload
 * 会原样返回对象，框架内部强转 String 直接 CCE），字符串 payload 走 StringMessageConverter，
 * 行为在任何 Spring 版本下都稳定
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RocketMQProducer implements MessageQueueProducer {

    private final RocketMQTemplate rocketMQTemplate;

    @Override
    public void send(String topic, String message) {
        try {
            String payload = JSONUtil.toJsonStr(MessageWrapper.<String>builder().data(message).build());
            rocketMQTemplate.syncSend(topic, payload);
        } catch (Exception e) {
            log.error("消息发送失败：{}", e.getMessage());
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), e.getMessage());
        }
    }
}
