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
 * <p>
 * 注意：内部维护跨行缓冲，不是线程安全的，每次流式调用应新建实例。
 */
public class SseParser {

    /**
     * 当前事件累积的 data 内容（多条 data 行之间用 \n 连接，无尾部换行）
     */
    private final StringBuilder dataBuffer = new StringBuilder();

    public List<SseEvent> parse(String line) {
        // 流结束兜底：还有未产出的内容时作为最后一个事件产出
        if (line == null) {
            return flush();
        }
        // 注释行忽略
        if (line.startsWith(":")) {
            return List.of();
        }
        // 空行表示一个事件结束
        if (line.isEmpty()) {
            return flush();
        }
        // data 行：剥掉 "data:" 前缀，紧跟的一个空格也剥掉
        if (line.startsWith("data:")) {
            String data = line.substring("data:".length());
            if (data.startsWith(" ")) {
                data = data.substring(1);
            }
            if (!dataBuffer.isEmpty()) {
                dataBuffer.append('\n');
            }
            dataBuffer.append(data);
            // 事件尚未结束（还没遇到空行），继续攒
            return List.of();
        }
        // event: / id: / retry: 等字段当前用不到，忽略
        return List.of();
    }

    /**
     * 产出当前缓冲中的事件并清空缓冲
     */
    private List<SseEvent> flush() {
        if (dataBuffer.isEmpty()) {
            return List.of();
        }
        SseEvent event = new SseEvent(dataBuffer.toString());
        dataBuffer.setLength(0);
        return List.of(event);
    }
}