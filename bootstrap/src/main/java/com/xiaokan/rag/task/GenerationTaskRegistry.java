package com.xiaokan.rag.task;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 进行中生成任务的注册表（内存版）。
 * 流式任务启动时注册，收尾（finish/error/canceled）时必须移除。
 * 单实例部署可用；多实例部署时需改为 Redis 发布订阅或网关按会话粘性路由。
 */
@Component
public class GenerationTaskRegistry {

    private final Map<String, GenerationTask> tasks = new ConcurrentHashMap<>();

    public void register(GenerationTask task) {
        tasks.put(task.getConversationId(), task);
    }

    public GenerationTask get(String conversationId) {
        return tasks.get(conversationId);
    }

    public void remove(String conversationId) {
        tasks.remove(conversationId);
    }
}
