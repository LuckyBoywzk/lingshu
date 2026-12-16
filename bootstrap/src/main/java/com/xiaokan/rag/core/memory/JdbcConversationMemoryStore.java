package com.xiaokan.rag.core.memory;

import com.xiaokan.llm.model.ChatMessage;
import com.xiaokan.llm.model.Role;
import com.xiaokan.rag.enums.ConversationStatus;
import com.xiaokan.rag.service.ConversationService;
import com.xiaokan.rag.service.MessageService;
import com.xiaokan.rag.service.bo.ConversationCreateBO;
import com.xiaokan.rag.service.bo.ConversationMessageBO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class JdbcConversationMemoryStore implements ConversationMemoryStore {

    private final MessageService messageService;
    private final ConversationService conversationService;

    @Override
    public List<ChatMessage> loadHistory(String conversationId) {
        int maxTurnSize = 5;
        List<ChatMessage> messageList = messageService.listMessages(maxTurnSize, conversationId);
        if (messageList.isEmpty()) {
            return List.of();
        }
        return messageList;
    }

    @Override
    public String append(String conversationId, ChatMessage chatMessage, String userId) {
        ConversationMessageBO messageBO = ConversationMessageBO.builder()
                .conversationId(conversationId)
                .role(chatMessage.getRole().getValue())
                .content(chatMessage.getContent())
                .build();
        String messageId = messageService.addMessage(messageBO);
        if (Role.USER.equals(chatMessage.getRole())) {
            ConversationCreateBO conversationCreateBO = ConversationCreateBO.builder()
                    .conversationId(conversationId)
                    .title("新对话")
                    .userId(userId)
                    .status(ConversationStatus.GENERATING.getValue())
                    .question(chatMessage.getContent())
                    .build();
            conversationService.createOrUpdate(conversationCreateBO);
        }
        return messageId;
    }
}
