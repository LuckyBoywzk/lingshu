package com.xiaokan.rag.core.prompt;

/**
 * 提示词常量
 * <p>
 * key 即 classpath:prompt/ 目录下的文件名（不含扩展名），
 * 如 QUESTION_REWRITE 对应 prompt/question-rewrite.md
 */
public final class PromptConstant {

    /**
     * 提示词文件所在 classpath 目录（含尾部斜杠）
     */
    public static final String PROMPT_DIR = "prompt/";

    /**
     * 提示词文件统一扩展名
     */
    public static final String PROMPT_EXT = ".md";

    /**
     * 查询改写：结合对话记忆与映射改写结果，拆分/合并出最终查询与子问题
     */
    public static final String QUESTION_REWRITE = "question-rewrite";

    /**
     * 标题生成：根据用户输入生成标题（仅在新对话创建时生成）
     */
    public static final String TITLE_GENERATION = "title-generation";

    /**
     * 意图分类：根据用户输入分类意图
     */
    public static final String INTENT_CLASSIFY = "intent-classify";

    private PromptConstant() {
    }
}
