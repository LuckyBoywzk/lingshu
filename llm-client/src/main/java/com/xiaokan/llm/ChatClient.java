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
}
