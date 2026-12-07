package com.xiaokan.rag.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 流式生成任务执行器配置
 */
@Configuration
public class ChatExecutorConfig {

    /**
     * 生成任务专用执行器：虚拟线程实现。
     * 每次流式对话占一个虚拟线程，阻塞等待上游 LLM 的 SSE 流；
     * 虚拟线程阻塞成本低、无需池化，实际并发上限由上游 LLM 服务容量决定。
     */
    @Bean(destroyMethod = "close")
    public ExecutorService chatGenerationExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
