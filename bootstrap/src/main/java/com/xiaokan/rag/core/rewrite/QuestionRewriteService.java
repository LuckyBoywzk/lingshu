package com.xiaokan.rag.core.rewrite;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.xiaokan.llm.ChatClient;
import com.xiaokan.llm.model.ChatMessage;
import com.xiaokan.llm.model.ChatRequest;
import com.xiaokan.llm.model.Role;
import com.xiaokan.rag.core.prompt.PromptConstant;
import com.xiaokan.rag.core.prompt.PromptLoadService;
import com.xiaokan.rag.properties.ChatProperties;
import com.xiaokan.rag.task.Cancelable;
import com.xiaokan.rag.task.GenerationCanceledException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionRewriteService implements QueryRewriteService {

    private final QuestionMappingService questionMappingService;
    private final PromptLoadService promptLoadService;
    private final ChatClient chatClient;
    private final ChatProperties chatProperties;

    private Integer MAX_ASSISTANT_MESSAGE = 2;

    @Value("${llm.question.split:false}")
    private boolean questionSplit;

    @Override
    public QueryRewriteResult rewrite(String userMessage, List<ChatMessage> memory, Cancelable cancelable) {
        // 覆盖"取消发生在阶段开始前"的窗口
        if (cancelable.canceled()) {
            throw new GenerationCanceledException();
        }
        String rewriteQuestion = questionMappingService.rewrite(userMessage);
        if (!questionSplit) {
            // llm 查询改写未开启是，直接用代码进行拆分
            return new QueryRewriteResult(rewriteQuestion, QuestionSplitter.split(userMessage));
        }
        return LlmQuestionRewrite(userMessage, rewriteQuestion, memory, cancelable);
    }

    private QueryRewriteResult LlmQuestionRewrite(String userMessage, String rewriteQuestion,
                                                  List<ChatMessage> memory, Cancelable cancelable) {
        List<ChatMessage> reliableHistory = handlingHistory(memory);

        // 选中任意一种构建方式
        // 方式1 - 去掉提示词中的【输入】块
//        String systemPrompt = promptLoadService.load(PromptConstant.QUESTION_REWRITE);
//        ChatRequest request = buildRequest1(systemPrompt, rewriteQuestion, reliableHistory);

        // 方式2
        String systemPrompt = promptLoadService.load(PromptConstant.QUESTION_REWRITE, Map.of(
                "history", JSONUtil.toJsonStr(reliableHistory),
                "user_query", rewriteQuestion
        ));
        ChatRequest request = buildRequest2(systemPrompt);

        QueryRewriteResult fallback = new QueryRewriteResult(rewriteQuestion, List.of(rewriteQuestion));
        QueryRewriteResult result;
        try {
            QueryRewriteResult parse = parseRewriteResult(chatClient.complete(request, cancelable::onCancel));
            result = parse == null ? fallback : parse;
        } catch (Exception e) {
            // 取消导致的中断优先于失败降级：中断向上传播，由编排器静默停止
            if (cancelable.canceled()) {
                throw new GenerationCanceledException(e);
            }
            log.error("llm 查询改写失败:{}", e.getMessage());
            result = fallback;
        }
        log.info("""
                原始输入:{}
                术语归一化:{}
                子问题拆分:{}
                """, userMessage, result.rewriteQuestion(), result.subQuestions());
        return result;
    }

    private ChatRequest buildRequest1(String systemPrompt, String rewriteQuestion, List<ChatMessage> reliableHistory) {
        List<ChatMessage> finalMessage = new ArrayList<>();
        finalMessage.add(ChatMessage.system(systemPrompt));
        finalMessage.addAll(reliableHistory);
        finalMessage.add(ChatMessage.user(rewriteQuestion));
        return ChatRequest.builder().
                model(chatProperties.getModel())
                .messages(finalMessage)
                .enableThinking(false)
                .temperature(0.3)
                .build();
    }

    private ChatRequest buildRequest2(String systemPrompt) {
        return ChatRequest.builder().
                model(chatProperties.getModel())
                .messages(List.of(ChatMessage.system(systemPrompt)))
                .enableThinking(false)
                .temperature(0.3)
                .build();
    }

    /**
     * 加载对话记忆中全部的用户消息，保留 2 轮的 AI 消息，确保 llm 更容易知道当前消息中的【指代名称】
     */
    private List<ChatMessage> handlingHistory(List<ChatMessage> memory) {
        List<ChatMessage> result = new ArrayList<>();

        for (int i = memory.size() - 1; i >= 0; i--) {
            if (memory.get(i).getRole() == Role.ASSISTANT) {
                if (MAX_ASSISTANT_MESSAGE > 0) {
                    result.add(memory.get(i));
                    MAX_ASSISTANT_MESSAGE--;
                }
                continue;
            }
            result.add(memory.get(i));
        }
        return result.reversed();
    }

    /**
     * 解析 llm 返回的 JSON 文本为查询改写结果
     * <p>
     * 期望格式：{"rewriteQuestion": "...", "subQuestions": ["...", "..."]}；
     * 兼容模型不守约的输出：剥离 ```json 代码块围栏、截取首个 { 到末个 } 之间的内容；
     * 任何解析失败或字段不合法都返回 null，由调用方决定兜底
     *
     * @param json llm 返回的原始文本
     * @return 解析结果；无法得到有效结果时返回 null
     */
    private QueryRewriteResult parseRewriteResult(String json) {
        try {
            String content = extractJson(json);
            if (StrUtil.isBlank(content)) {
                log.warn("llm 改写输出为空");
                return null;
            }

            JSONObject obj = JSONUtil.parseObj(content);
            String rewriteQuestion = obj.getStr("rewriteQuestion");
            if (StrUtil.isBlank(rewriteQuestion)) {
                log.warn("llm 改写输出缺少 rewriteQuestion 字段");
                return null;
            }

            List<String> subQuestions = parseSubQuestions(obj, rewriteQuestion);
            return new QueryRewriteResult(rewriteQuestion.trim(), subQuestions);
        } catch (Exception e) {
            log.warn("llm 改写输出解析失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 截取首个 { 到末个 } 之间的内容，剥掉代码块围栏或模型附带的多余说明文字
     */
    private String extractJson(String json) {
        if (StrUtil.isBlank(json)) {
            return "";
        }
        int start = json.indexOf('{');
        int end = json.lastIndexOf('}');
        return start >= 0 && end > start ? json.substring(start, end + 1) : "";
    }

    /**
     * 解析子问题列表：缺失或为空时按单问题返回最终查询本身，保证永不返回空列表
     */
    private List<String> parseSubQuestions(JSONObject obj, String rewriteQuestion) {
        JSONArray array = obj.getJSONArray("subQuestions");
        if (array == null) {
            return List.of(rewriteQuestion);
        }
        List<String> subQuestions = array.toList(String.class).stream()
                .filter(StrUtil::isNotBlank)
                .map(String::trim)
                .toList();
        return subQuestions.isEmpty() ? List.of(rewriteQuestion) : subQuestions;
    }
}
