package com.xiaokan.rag.core.rewrite;

import cn.hutool.core.util.StrUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 子问题拆分工具类：把用户一条输入中包含的多个问题拆分成独立的子问题列表
 * <p>
 * 纯规则实现（不调 LLM），两级策略：
 * 1. 强边界拆分：问号/分号/句号/叹号/换行，是多问题的可靠分隔符；
 * 2. 连接词拆分：强边界拆不开时（如「什么是RAG，顺便介绍一下Agent」），
 * 按连接词尝试拆分，且要求拆出的每个片段都含疑问/祈使语义词才生效，
 * 防止「知识库和向量库的区别是什么」这类含「和」的单一问题被误拆。
 * <p>
 * 规则方法无法覆盖所有口语表达，拆不动的输入按原句单元素返回，交由下游兜底
 */
public final class QuestionSplitter {

    /**
     * 强边界（lookbehind 把标点保留在前一段末尾，子问题读起来语义完整）
     */
    private static final Pattern HARD_BOUNDARY = Pattern.compile("(?<=[？！?！!；;\n\r。])\\s*");

    /**
     * 连接词，长词在前避免被短词抢先命中
     */
    private static final Pattern CONJUNCTION = Pattern.compile(
            "顺便问一下|顺便说一下|顺便|此外|另外|其次|同时|并且|而且|然后|接着|还有|再帮我|再给我");

    /**
     * 疑问语义词
     */
    private static final Pattern INTERROGATIVE = Pattern.compile(
            "什么|怎么|怎样|如何|为什么|为啥|为何|哪些|哪个|哪|多少|多久|几|吗|呢");

    /**
     * 祈使语义词（「顺便介绍一下Agent」这类没有疑问词但也是独立问题的片段）
     */
    private static final Pattern IMPERATIVE = Pattern.compile(
            "介绍|讲讲|说说|解释|说明|对比|比较|分析|总结|推荐|查询|查一下|查下|翻译|列出|列举|生成|写一下|写个");

    /**
     * 片段首尾需要剥掉的填充标点（刻意不含 ？?!，子问题保留问号语义）
     */
    private static final String EDGE_FILLER = "，,、。；;：:～~　 ";

    private QuestionSplitter() {
    }

    /**
     * 拆分子问题
     *
     * @param userMessage 用户原始输入
     * @return 子问题列表；拆不出多个问题时返回仅含原句的单元素列表，保证永不返回空列表
     */
    public static List<String> split(String userMessage) {
        if (StrUtil.isBlank(userMessage)) {
            return List.of(userMessage == null ? "" : userMessage);
        }
        String text = userMessage.trim();

        List<String> parts = splitByHardBoundary(text);
        if (parts.size() <= 1) {
            parts = splitByConjunction(text);
        }
        // 兜底：任何路径产不出结果都返回原消息
        return parts.isEmpty() ? List.of(text) : parts;
    }

    private static List<String> splitByHardBoundary(String text) {
        List<String> parts = new ArrayList<>();
        for (String segment : HARD_BOUNDARY.split(text)) {
            String part = trimFiller(segment);
            if (StrUtil.isNotBlank(part)) {
                parts.add(part);
            }
        }
        return parts;
    }

    private static List<String> splitByConjunction(String text) {
        // 整句没有任何疑问/祈使语义词，直接按单问题返回
        if (!INTERROGATIVE.matcher(text).find() && !IMPERATIVE.matcher(text).find()) {
            return List.of(text);
        }
        String[] segments = CONJUNCTION.split(text);
        if (segments.length <= 1) {
            return List.of(text);
        }
        // 拆出的每个片段都必须含疑问/祈使语义词，任一片段不满足则放弃拆分
        for (String segment : segments) {
            String trimmed = segment.trim();
            if (StrUtil.isBlank(trimmed)
                    || (!INTERROGATIVE.matcher(trimmed).find() && !IMPERATIVE.matcher(trimmed).find())) {
                return List.of(text);
            }
        }
        List<String> parts = new ArrayList<>();
        for (String segment : segments) {
            String part = trimFiller(segment);
            if (StrUtil.isNotBlank(part)) {
                parts.add(part);
            }
        }
        return parts.size() > 1 ? parts : List.of(text);
    }

    private static String trimFiller(String s) {
        int start = 0;
        int end = s.length();
        while (start < end && EDGE_FILLER.indexOf(s.charAt(start)) >= 0) {
            start++;
        }
        while (end > start && EDGE_FILLER.indexOf(s.charAt(end - 1)) >= 0) {
            end--;
        }
        return s.substring(start, end);
    }
}
