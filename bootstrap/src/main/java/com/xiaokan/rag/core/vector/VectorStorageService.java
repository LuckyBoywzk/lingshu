package com.xiaokan.rag.core.vector;

import com.xiaokan.knowledge.dao.entity.VectorDO;

import java.util.List;

public interface VectorStorageService {
    /**
     * 批量插入向量
     * @param vectors 向量列表
     */
    void insertBatch(List<VectorDO> vectors);

    /**
     * 根据chunkIds删除向量
     * @param chunkIds 分块ID列表
     */
    void deleteByChunkIds(List<String> chunkIds);
}
