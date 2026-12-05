package com.xiaokan.rag.sse;

import com.google.gson.Gson;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

/**
 * SSE 事件发送器：把业务事件统一序列化为 JSON 后按事件名推送。
 * 显式转 JSON 字符串再传给 SseEmitter，协议格式完全可控。
 * 每次流式请求创建一个实例，由生成线程独占调用。
 */
public class ChatSseSender {

    private static final Gson GSON = new Gson();

    private final SseEmitter sseEmitter;

    public ChatSseSender(SseEmitter sseEmitter) {
        this.sseEmitter = sseEmitter;
    }

    /**
     * 发送一个具名事件
     *
     * @return true 发送成功；false 前端已断开连接，调用方应停止生成并走收尾逻辑
     */
    public boolean send(ChatEventType type, Object payload) {
        try {
            sseEmitter.send(SseEmitter.event()
                    .name(type.getName())
                    .data(GSON.toJson(payload), MediaType.APPLICATION_JSON));
            return true;
        } catch (IOException e) {
            // 前端断开是流式场景的常态，不算异常，交由调用方决定收尾方式
            return false;
        }
    }

    /**
     * 结束推送并关闭连接
     */
    public void complete() {
        sseEmitter.complete();
    }
}
