package com.xiaokan.knowledge.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaokan.knowledge.controller.request.ChunkPageRequest;
import com.xiaokan.knowledge.controller.vo.ChunkVO;

public interface DocumentChunkService {
    /**
     * 获取文档分块列表
     *
     * @param request 分页请求
     * @param docId 文档id
     * @return 分页结果
     */
    IPage<ChunkVO> list(String docId, ChunkPageRequest request);
}
