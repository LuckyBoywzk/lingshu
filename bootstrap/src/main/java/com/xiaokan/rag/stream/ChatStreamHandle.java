package com.xiaokan.rag.stream;

import com.xiaokan.rag.sse.ChatSseSender;
import com.xiaokan.rag.task.ConversationContext;
import com.xiaokan.rag.task.GenerationTask;
import lombok.Builder;
import lombok.Getter;

/**
 * 一次流式生成的请求级参数包，随请求创建、由 ChatStreamListener 捕获使用。
 * 会话归属的收尾状态都通过 conversation 对象回写。
 */
@Getter
@Builder
public class ChatStreamHandle {

    private final ChatSseSender sender;

    private final GenerationTask task;

    private final ConversationContext context;

    private final String conversationId;
}
