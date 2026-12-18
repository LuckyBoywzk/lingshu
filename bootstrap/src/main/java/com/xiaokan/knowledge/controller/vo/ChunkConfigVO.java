package com.xiaokan.knowledge.controller.vo;

import lombok.Builder;
import lombok.Data;

/**
 * 分块配置
 */
@Data
@Builder
public class ChunkConfigVO {

    /**
     * 块大小
     */
    private Integer chunkSize;

    /**
     * 重叠度
     */
    private Integer overlap;

    /**
     * 可容忍度
     */
    private Integer tolerance;
}
