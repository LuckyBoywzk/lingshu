package com.xiaokan.llm;

import com.xiaokan.llm.model.ChatRequest;
import com.xiaokan.llm.streaming.ChatStreamListener;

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
     * 适用于标题生成、检索改写等非流式场景。
     */
    String complete(ChatRequest request);
}
