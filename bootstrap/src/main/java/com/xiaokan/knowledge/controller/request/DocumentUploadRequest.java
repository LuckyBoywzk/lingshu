package com.xiaokan.knowledge.controller.request;

import lombok.Data;

@Data
public class DocumentUploadRequest {
    /**
     * 块大小
     */
    private Integer chunkSize;

    /**
     * 重叠度
     */
    private Integer overlap;

    /**
     * 可容忍倍数：最大容忍度 = chunkSize × tolerance，单个结构超此上限时按 chunkSize 强制切分
     */
    private Integer tolerance;
}
