package com.xiaokan.config;

import cn.hutool.core.thread.ThreadFactoryBuilder;
import com.alibaba.ttl.threadpool.TtlExecutors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.Executor;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 聊天生成任务执行器配置
 */
@Configuration
public class ThreadPoolExecutorConfig {

    private static final int CPU_COUNT = Runtime.getRuntime().availableProcessors();

    /**
     * 聊天入口执行器：TtlExecutors 包装的固定平台线程池。
     * 核心数即全局同时生成的会话数上限；每个任务阻塞等待上游 LLM 的 SSE 流直到收尾，
     * 占用时间长，SynchronousQueue 不排队，超并发由 AbortPolicy 直接拒绝。
     * UserContext 基于 TTL 透传，任务执行前后自动做快照恢复，线程复用不串号。
     */
    @Bean
    public Executor chatEntryExecutor() {
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
            10,
                10,
                60,
                TimeUnit.SECONDS,
                new SynchronousQueue<>(),
                ThreadFactoryBuilder.create()
                        .setNamePrefix("chat_entry_thread_")
                        .build(),
                new ThreadPoolExecutor.AbortPolicy()
        );
        executor.allowCoreThreadTimeOut(true);
        return TtlExecutors.getTtlExecutor(executor);
    }

    /**
     * 意图识别执行器：TtlExecutors 包装的可伸缩平台线程池。
     * 核心数即全局同时识别的意图数上限；每个任务阻塞等待上游 LLM 的 SSE 流直到收尾，
     * 占用时间长，SynchronousQueue 不排队，超并发由 CallerRunsPolicy 退化为有界队列。
     * UserContext 基于 TTL 透传，任务执行前后自动做快照恢复，线程复用不串号。
     */
    @Bean
    public Executor intentClassifyExecutor() {
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                CPU_COUNT,
                CPU_COUNT << 1,
                60,
                TimeUnit.SECONDS,
                new SynchronousQueue<>(),
                ThreadFactoryBuilder.create()
                        .setNamePrefix("intent_classify_thread_")
                        .build(),
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
        return TtlExecutors.getTtlExecutor(executor);
    }
}
