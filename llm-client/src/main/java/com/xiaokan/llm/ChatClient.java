package com.xiaokan.llm;

import com.xiaokan.llm.model.ChatRequest;
import com.xiaokan.llm.streaming.ChatStreamListener;

import java.util.function.Consumer;

/**
 * 聊天客户端门面接口，llm-client 模块对外的唯一入口
 */
public interface ChatClient {

    /**
     * 流式对话，增量结果通过 listener 回调返回
     */
    void streamChat(ChatRequest request, ChatStreamListener listener);

    /**
     * 同步对话，阻塞直到生成完成，返回完整回复文本。
     * 内部复用流式通道收集结果；请求失败时抛 LlmException。
     * 适用于标题生成等不需要取消响应的非流式场景。
     */
    String complete(ChatRequest request);

    /**
     * 同步对话，支持取消：cancelCallback 在请求发出前回传上游取消动作（OkHttp call::cancel），
     * 业务侧收到取消信号时调用它中断阻塞中的请求；请求失败抛 LlmException。
     * 适用于管道内的改写、意图打分等可取消的非流式场景。
     */
    default String complete(ChatRequest request, Consumer<Runnable> cancelCallback) {
        return complete(request);
    }
}
