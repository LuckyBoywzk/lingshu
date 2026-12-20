package com.xiaokan.knowledge.mq;

import cn.hutool.core.lang.TypeReference;
import cn.hutool.json.JSONUtil;
import com.xiaokan.knowledge.service.KnowledgeDocumentService;
import com.xiaokan.mq.MessageWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/**
 * 文档分块消息消费者
 * <p>
 * 直接接收 String payload 并用 hutool 反序列化，与生产端 RocketMQProducer 的显式 JSON
 * 字符串方案对称：不依赖 rocketmq-spring composite converter 在 Spring Framework 7 下的
 * POJO 转换行为（该路径会把 POJO 原样返回/丢字段），任何环境下序列化行为一致。
 * 脏消息（空/反序列化失败/data 为空）记录 warn 后正常返回=消费确认，避免无限重试
 */
@Slf4j
@Component
@RequiredArgsConstructor
@RocketMQMessageListener(
        consumerGroup = "knowledge-document-chunk_cg",
        topic = "knowledge-document-chunk_topic")
public class KnowledgeDocumentChunkConsumer implements RocketMQListener<String> {

    private final KnowledgeDocumentService knowledgeDocumentService;

    @Override
    public void onMessage(String raw) {
        if (raw == null || raw.isBlank()) {
            log.warn("分块消息 payload 为空，跳过");
            return;
        }
        MessageWrapper<String> wrapper;
        try {
            wrapper = JSONUtil.toBean(raw, new TypeReference<MessageWrapper<String>>() {}, false);
        } catch (Exception e) {
            log.warn("分块消息反序列化失败，跳过: {}", raw, e);
            return;
        }
        String data = wrapper == null ? null : wrapper.getData();
        if (data == null || data.isBlank()) {
            log.warn("分块消息 data 为空，跳过: {}", raw);
            return;
        }
        knowledgeDocumentService.executeChunk(data);
    }
}
