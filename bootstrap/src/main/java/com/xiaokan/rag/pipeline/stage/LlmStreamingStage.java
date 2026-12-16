package com.xiaokan.rag.pipeline.stage;

import com.xiaokan.llm.ChatClient;
import com.xiaokan.rag.pipeline.ChatPipelineContext;
import com.xiaokan.rag.pipeline.ChatPipelineStage;
import com.xiaokan.rag.stream.ChatStreamHandle;
import com.xiaokan.rag.stream.ChatStreamHandler;
import com.xiaokan.rag.task.ConversationContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 阶段 7：发起 LLM 流式调用（必需阶段，管道最后一个阶段）。
 * 该调用阻塞至流结束（或出错/取消），全部增量回调与 finish/canceled/error
 * 三种收尾由 ChatStreamHandler 负责，本阶段只负责建立流。
 */
@Slf4j
@Order(700)
@Component
@RequiredArgsConstructor
public class LlmStreamingStage implements ChatPipelineStage {

    private final ChatClient chatClient;
    private final ChatStreamHandler chatStreamHandler;

    @Override
    public String name() {
        return "llm-streaming";
    }

    @Override
    public boolean required() {
        return true;
    }

    @Override
    public void execute(ChatPipelineContext ctx) {
        ConversationContext conversationContext = new ConversationContext();
        ChatStreamHandle handle = ChatStreamHandle.builder()
                .sender(ctx.getSender())
                .task(ctx.getTask())
                .context(conversationContext)
                .conversationId(ctx.getConversationId())
                .build();
        chatClient.streamChat(ctx.getChatRequest(), chatStreamHandler.createListener(handle));
    }
}
