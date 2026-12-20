package com.xiaokan.knowledge.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xiaokan.knowledge.controller.request.ChunkPageRequest;
import com.xiaokan.knowledge.controller.vo.ChunkVO;
import com.xiaokan.knowledge.dao.entity.DocumentChunkDO;
import com.xiaokan.knowledge.dao.mapper.DocumentChunkMapper;
import com.xiaokan.knowledge.service.DocumentChunkService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DocumentChunkServiceImpl implements DocumentChunkService {

    private final DocumentChunkMapper documentChunkMapper;

    @Override
    public IPage<ChunkVO> list(String docId, ChunkPageRequest request) {
        Page<DocumentChunkDO> page = new Page<>(request.getCurrent(), request.getSize());
        Page<DocumentChunkDO> pageResult = documentChunkMapper.selectPage(page,
                Wrappers.lambdaQuery(DocumentChunkDO.class)
                        .eq(DocumentChunkDO::getDocumentId, docId)
                        .like(DocumentChunkDO::getContent, request.getKeyword())
                        .orderByAsc(DocumentChunkDO::getChunkIndex)
        );
        return pageResult.convert(chunkDO -> ChunkVO.builder()
                    .id(chunkDO.getId())
                    .documentId(chunkDO.getDocumentId())
                    .knowledgeBaseId(chunkDO.getKnowledgeBaseId())
                    .chunkIndex(chunkDO.getChunkIndex())
                    .content(chunkDO.getContent())
                    .embeddingText(chunkDO.getEmbeddingText())
                    .tokenCount(chunkDO.getTokenCount())
                    .createTime(chunkDO.getCreateTime())
                    .build()
        );
    }
}
