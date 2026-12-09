package com.xiaokan.llm.client;

import com.google.gson.JsonObject;

import java.util.function.BiConsumer;

/**
 * LLM 厂商枚举。
 * 各家 API 整体遵循 OpenAI 兼容协议，差异集中在"思考开关"这类扩展参数的格式上，
 * 每个枚举值负责把统一的 enableThinking（Boolean）翻译成自家请求体的参数格式。
 * 接入新厂商时新增枚举值即可，无需改动客户端代码。
 */
public enum LlmProvider {

    /**
     * DeepSeek 官方 API：thinking 为对象格式 {"type": "enabled" | "disabled"}
     */
    DEEPSEEK((body, enableThinking) -> {
        if (enableThinking == null) {
            return;
        }
        JsonObject thinking = new JsonObject();
        thinking.addProperty("type", enableThinking ? "enabled" : "disabled");
        body.add("thinking", thinking);
    }),

    /**
     * 阿里千问（DashScope OpenAI 兼容模式）：enable_thinking 布尔字段
     */
    QWEN(LlmProvider::applyEnableThinking),

    /**
     * SiliconFlow：enable_thinking 布尔字段
     */
    SILICONFLOW(LlmProvider::applyEnableThinking),

    /**
     * 无思考开关参数的厂商（OpenAI、混元等）：忽略该参数
     */
    NONE((body, enableThinking) -> {
    });

    private final BiConsumer<JsonObject, Boolean> thinkingParamApplicator;

    LlmProvider(BiConsumer<JsonObject, Boolean> thinkingParamApplicator) {
        this.thinkingParamApplicator = thinkingParamApplicator;
    }

    /**
     * 把思考开关写入 OpenAI 兼容请求体；null 表示业务层未指定，交由模型默认行为
     */
    public void applyThinkingParams(JsonObject requestBody, Boolean enableThinking) {
        thinkingParamApplicator.accept(requestBody, enableThinking);
    }

    /**
     * 按配置名解析，大小写不敏感；未配置或配置错误时抛异常，在启动期就暴露问题
     */
    public static LlmProvider of(String name) {
        for (LlmProvider provider : values()) {
            if (provider.name().equalsIgnoreCase(name)) {
                return provider;
            }
        }
        throw new IllegalArgumentException("未知的 LLM provider 配置: " + name);
    }

    private static void applyEnableThinking(JsonObject requestBody, Boolean enableThinking) {
        if (enableThinking != null) {
            requestBody.addProperty("enable_thinking", enableThinking);
        }
    }
}
