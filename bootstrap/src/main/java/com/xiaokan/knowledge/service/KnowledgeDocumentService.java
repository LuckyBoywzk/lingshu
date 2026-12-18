package com.xiaokan.knowledge.service;

import com.xiaokan.knowledge.controller.request.DocumentUploadRequest;
import com.xiaokan.knowledge.controller.vo.DocumentVO;
import org.springframework.web.multipart.MultipartFile;

public interface KnowledgeDocumentService {
    /**
     * 上传知识库文档
     *
     * @param kbId 知识库 id
     * @param file 上传文档
     * @param request 请求参数
     * @return 响应参数
     */
    DocumentVO upload(String kbId, MultipartFile file, DocumentUploadRequest request);
}
