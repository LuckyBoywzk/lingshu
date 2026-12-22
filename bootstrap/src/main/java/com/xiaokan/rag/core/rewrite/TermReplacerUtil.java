package com.xiaokan.rag.core.rewrite;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 术语归一化替换工具类：把用户输入中的来源词（source）替换为标准术语（standard_term）
 */
public final class TermReplacerUtil {

    /**
     * ASCII 词根边界断言：source 以英文/数字开头或结尾时，
     * 要求匹配位置两侧不是英文/数字，避免 "RAG" 误替换进 "fragment" 这类英文单词内部；
     * 中文等非 ASCII 词没有词边界概念，直接做包含替换
     */
    private static final String WORD_BOUNDARY_LEFT = "(?<![A-Za-z0-9])";
    private static final String WORD_BOUNDARY_RIGHT = "(?![A-Za-z0-9])";

    private TermReplacerUtil() {
    }

    /**
     * 替换所有匹配的子字符串
     *
     * @param text   输入文本
     * @param source 源字符串
     * @param target 目标字符串
     * @return 替换后的文本
     */
    public static String replaceAll(String text, String source, String target) {
        StringBuilder regex = new StringBuilder();
        if (isAsciiWordChar(source.charAt(0))) {
            regex.append(WORD_BOUNDARY_LEFT);
        }
        regex.append(Pattern.quote(source));
        if (isAsciiWordChar(source.charAt(source.length() - 1))) {
            regex.append(WORD_BOUNDARY_RIGHT);
        }
        Pattern pattern = Pattern.compile(regex.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        Matcher matcher = pattern.matcher(text);
        return matcher.replaceAll(Matcher.quoteReplacement(target));
    }

    private static boolean isAsciiWordChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9');
    }
}
