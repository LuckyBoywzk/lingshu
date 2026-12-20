package com.xiaokan.knowledge.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaokan.common.Result;
import com.xiaokan.common.Results;
import com.xiaokan.knowledge.controller.request.ChunkPageRequest;
import com.xiaokan.knowledge.controller.vo.ChunkVO;
import com.xiaokan.knowledge.service.DocumentChunkService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * 知识库文档分块控制器
 */
@RestController
@RequiredArgsConstructor
public class KnowledgeChunkController {

    private final DocumentChunkService documentChunkService;

    /**
     * 获取文档分块列表
     */
    @GetMapping("/document/chunk/list/{doc_id}")
    public Result<IPage<ChunkVO>> list(@PathVariable("doc_id") String docId, ChunkPageRequest request) {
        IPage<ChunkVO> page = documentChunkService.list(docId, request);
        return Results.success(page);
    }
}
