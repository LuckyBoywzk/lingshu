package com.xiaokan.rag.service;

import com.xiaokan.llm.ChatClient;
import com.xiaokan.llm.model.ChatMessage;
import com.xiaokan.llm.model.ChatRequest;
import com.xiaokan.rag.core.prompt.PromptConstant;
import com.xiaokan.rag.core.prompt.PromptLoadService;
import com.xiaokan.rag.properties.ChatProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 会话标题生成器：用回答全文调 LLM 生成短标题。
 * 任何失败（请求异常、输出超长、输出为空）都退回兜底标题，不影响主流程。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatTitleGenerator {

    /**
     * 标题最大长度，超过视为模型输出不符合要求，退回兜底标题
     */
    private static final int MAX_TITLE_LENGTH = 20;

    /**
     * 送入标题生成的回答全文截断长度，节省 token
     */
    private static final int MAX_ANSWER_LENGTH = 500;

    private final ChatClient chatClient;
    private final ChatProperties chatProperties;
    private final PromptLoadService promptLoadService;

    /**
     * 生成会话标题
     *
     * @param answer        本次回答全文
     * @param fallbackTitle 兜底标题（用户消息截断）
     * @return 生成的标题；生成失败时返回兜底标题
     */
    public String generateTitle(String answer, String fallbackTitle) {
        String systemPrompt = promptLoadService.load(PromptConstant.TITLE_GENERATION);
        try {
            ChatRequest request = ChatRequest.builder()
                    .model(chatProperties.getModel())
                    .temperature(0.3)
                    .addMessage(ChatMessage.system(systemPrompt))
                    .addMessage(ChatMessage.user(truncate(answer)))
                    .build();
            String title = chatClient.complete(request).trim();
            if (title.isBlank() || title.length() > MAX_TITLE_LENGTH) {
                return fallbackTitle;
            }
            return title;
        } catch (Exception e) {
            log.warn("标题生成失败，使用兜底标题", e);
            return fallbackTitle;
        }
    }

    private String truncate(String answer) {
        return answer.length() <= MAX_ANSWER_LENGTH ? answer : answer.substring(0, MAX_ANSWER_LENGTH);
    }
}
