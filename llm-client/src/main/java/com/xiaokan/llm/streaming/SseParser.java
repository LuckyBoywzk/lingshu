package com.xiaokan.llm.streaming;

import java.util.List;

/**
 * SSE 线格式解析器，与业务无关，可复用于任何 SSE 接口。
 * 使用方式：逐行喂入（readUtf8Line 的返回值），每行返回解析完成的 SseEvent 列表。
 * <p>
 * 处理规则（SSE 标准）：
 * - 空行表示一个事件结束
 * - "data: xxx" 为数据行，同一事件内多条相邻 data 行合并为一个 SseEvent
 * - 注释行（以 ":" 开头）忽略
 * - "[DONE]" 为 OpenAI 风格流的结束标志，原样透出，由上层判断
 */
public class SseParser {

    public List<SseEvent> parse(String line) {
        // TODO: 维护跨行状态（当前事件的 data 缓冲），空行时产出 SseEvent
        return List.of();
    }
}
