package com.xiaokan.rag.core.memory;

import cn.hutool.core.util.StrUtil;
import com.xiaokan.llm.model.ChatMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
public class DefaultConversationMemoryService implements ConversationMemoryService {

    private final ConversationMemoryStore memoryStore;

    public DefaultConversationMemoryService(ConversationMemoryStore memoryStore) {
        this.memoryStore = memoryStore;
    }

    @Override
    public List<ChatMessage> load(String conversationId) {
        if (StrUtil.isBlank(conversationId)) {
            return List.of();
        }
        long startTime = System.currentTimeMillis();
        List<ChatMessage> messages = memoryStore.loadHistory(conversationId);
        log.info("对话记忆[{}]加载耗时: {}ms", conversationId, System.currentTimeMillis() - startTime);

        return messages;
    }

    @Override
    public String append(String conversationId, ChatMessage chatMessage, String userId) {
        if (chatMessage == null) {
            return null;
        }
        return memoryStore.append(conversationId, chatMessage, userId);
    }
}
