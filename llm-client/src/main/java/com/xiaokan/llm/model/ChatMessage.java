package com.xiaokan.llm.model;

import lombok.Getter;

/**
 * 聊天消息：role + content
 */
@Getter
public class ChatMessage {

    private final Role role;
    private final String content;

    private ChatMessage(Role role, String content) {
        this.role = role;
        this.content = content;
    }

    public static ChatMessage of(Role role, String content) {
        return new ChatMessage(role, content);
    }

    public static ChatMessage system(String content) {
        return new ChatMessage(Role.SYSTEM, content);
    }

    public static ChatMessage user(String content) {
        return new ChatMessage(Role.USER, content);
    }

    public static ChatMessage assistant(String content) {
        return new ChatMessage(Role.ASSISTANT, content);
    }
}
