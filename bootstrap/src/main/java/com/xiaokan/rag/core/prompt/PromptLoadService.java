package com.xiaokan.rag.core.prompt;

import java.util.Map;

/**
 * 提示词加载服务
 */
public interface PromptLoadService {

    /**
     * 加载提示词原文
     *
     * @param key 提示词 key（见 {@link PromptConstant}），对应 classpath:prompt/ 下的文件名
     * @return 提示词全文
     */
    String load(String key);

    /**
     * 加载提示词并替换占位符
     * <p>
     * 模板中以 {name} 标记占位符，如「用户输入：{userMessage}」；
     * args 中不存在的占位符保持原样，值为 null 的占位符替换为空串
     *
     * @param key   提示词 key（见 {@link PromptConstant}）
     * @param args  占位符名 -> 替换值
     * @return 替换后的提示词全文
     */
    String load(String key, Map<String, String> args);
}
