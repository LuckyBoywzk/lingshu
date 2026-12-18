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
     * 可容忍度
     */
    private Integer tolerance;
}
