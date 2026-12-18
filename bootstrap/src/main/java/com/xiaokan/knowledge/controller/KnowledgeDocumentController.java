package com.xiaokan.knowledge.controller;

import com.xiaokan.common.Result;
import com.xiaokan.common.Results;
import com.xiaokan.knowledge.controller.request.DocumentUploadRequest;
import com.xiaokan.knowledge.controller.vo.ChunkConfigVO;
import com.xiaokan.knowledge.controller.vo.DocumentVO;
import com.xiaokan.knowledge.properties.KnowledgeProperties;
import com.xiaokan.knowledge.service.KnowledgeDocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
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
}
