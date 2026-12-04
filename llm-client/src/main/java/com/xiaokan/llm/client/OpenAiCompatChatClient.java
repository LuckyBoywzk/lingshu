package com.xiaokan.llm.client;

import com.xiaokan.llm.ChatClient;
import com.xiaokan.llm.model.ChatRequest;
import com.xiaokan.llm.streaming.ChatStreamListener;
import okhttp3.OkHttpClient;

/**
 * OpenAI 兼容协议实现（DeepSeek / Qwen 等均为该格式）
 */
public class OpenAiCompatChatClient implements ChatClient {

    private final String baseUrl;
    private final String apiKey;

    /**
     * OkHttpClient 内部持有线程池和连接池，必须单例复用，不能每次请求都创建
     */
    private final OkHttpClient httpClient;

    public OpenAiCompatChatClient(String baseUrl, String apiKey) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.httpClient = new OkHttpClient.Builder().build();
    }

    @Override
    public void streamChat(ChatRequest request, ChatStreamListener listener) {
        // TODO: 构建 ChatRequest 请求体 -> 发起 OkHttp 调用 -> SseParser 逐行解析 -> 回调 listener
    }
}
