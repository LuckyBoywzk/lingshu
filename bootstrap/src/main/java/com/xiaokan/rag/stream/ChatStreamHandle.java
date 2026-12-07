package com.xiaokan.rag.stream;

import com.xiaokan.rag.dao.entity.ConversationDO;
import com.xiaokan.rag.sse.ChatSseSender;
import com.xiaokan.rag.task.ConversationContext;
import com.xiaokan.rag.task.GenerationTask;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 一次流式生成的请求级参数包，随请求创建、由 ChatStreamListener 捕获使用。
 * 会话归属的收尾状态都通过 conversation 对象回写。
 */
@Getter
@RequiredArgsConstructor
public class ChatStreamHandle {

    private final ChatSseSender sender;

    private final GenerationTask task;

    private final ConversationContext context;

    private final ConversationDO conversation;

    /**
     * 是否为新会话的第一条消息（只有此时才生成 LLM 标题）
     */
    private final boolean newConversation;
}
