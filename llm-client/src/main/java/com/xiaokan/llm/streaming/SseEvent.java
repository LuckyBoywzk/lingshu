package com.xiaokan.llm.streaming;

import lombok.Getter;
import lombok.ToString;

/**
 * SSE 协议事件（线格式层面，与具体业务无关）
 */
@Getter
@ToString
public class SseEvent {

    /**
     * data 行的内容，同一事件的多条 data 行按换行符拼接
     */
    private final String data;

    public SseEvent(String data) {
        this.data = data;
    }
}
