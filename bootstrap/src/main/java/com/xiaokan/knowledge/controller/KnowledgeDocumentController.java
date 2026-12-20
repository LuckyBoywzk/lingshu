package com.xiaokan.knowledge.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaokan.common.Result;
import com.xiaokan.common.Results;
import com.xiaokan.knowledge.controller.request.DocumentPageRequest;
import com.xiaokan.knowledge.controller.request.DocumentUploadRequest;
import com.xiaokan.knowledge.controller.vo.ChunkConfigVO;
import com.xiaokan.knowledge.controller.vo.DocumentVO;
import com.xiaokan.knowledge.properties.KnowledgeProperties;
import com.xiaokan.knowledge.service.KnowledgeDocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 知识库文档控制器
 */
@RestController
@RequiredArgsConstructor
public class KnowledgeDocumentController {

    private final KnowledgeDocumentService knowledgeDocumentService;
    private final KnowledgeProperties knowledgeProperties;

    /**
     * 获取文档上传默认分块配置
     */
    @GetMapping("/knowledge/doc/chunk-config")
    public Result<ChunkConfigVO> getChunkConfig() {
        return Results.success(ChunkConfigVO.builder()
                .chunkSize(knowledgeProperties.getChunkSize())
                .overlap(knowledgeProperties.getOverlap())
                .tolerance(knowledgeProperties.getTolerance())
                .rowsPerChunk(knowledgeProperties.getRowsPerChunk())
                .build());
    }

    /**
     * 上传知识库文档
     */
    @PostMapping(value = "/knowledge/doc/upload/{kb_id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<DocumentVO> uploadDocument(@PathVariable(value = "kb_id") String kbId,
                                             @RequestPart MultipartFile file,
                                             @ModelAttribute DocumentUploadRequest request) {
        return Results.success(knowledgeDocumentService.upload(kbId, file, request));
    }

    /**
     * 开始分块处理
     */
    @PostMapping("/knowledge/doc/startChunk/{id}")
    public Result<Void> startChunk(@PathVariable("id") String id) {
        knowledgeDocumentService.startChunk(id);
        return Results.success();
    }

    /**
     * 获取知识库文档分页列表
     */
    @GetMapping("/knowledge/doc/list/{kb_id}")
    public Result<IPage<DocumentVO>> listDocuments(@PathVariable("kb_id") String kbId, DocumentPageRequest request) {
        IPage<DocumentVO> page = knowledgeDocumentService.listDocuments(kbId, request);
        return Results.success(page);
    }

    /**
     * 获取知识库文档详情
     */
    @GetMapping("/knowledge/doc/{id}")
    public Result<DocumentVO> getDocument(@PathVariable("id") String id) {
        return Results.success(knowledgeDocumentService.getDocument(id));
    }

    /**
     * 删除知识库文档
     */
    @DeleteMapping("/knowledge/doc/{id}")
    public Result<Void> deleteDocument(@PathVariable("id") String id) {
        knowledgeDocumentService.deleteDocument(id);
        return Results.success();
    }
}
