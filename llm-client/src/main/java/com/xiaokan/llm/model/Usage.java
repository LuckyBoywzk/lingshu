package com.xiaokan.llm.model;

import lombok.Builder;
import lombok.Getter;

/**
 * token 用量统计
 */
@Getter
@Builder
public class Usage {

    private final Integer promptTokens;
    private final Integer completionTokens;
    private final Integer totalTokens;
}
