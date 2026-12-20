package com.xiaokan.knowledge.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaokan.knowledge.controller.request.DocumentPageRequest;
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

    /**
     * 开始分块处理
     *
     * @param docId 文档id
     */
    void startChunk(String docId);

    /**
     * 消费者开始分块处理
     *
      * @param docId 文档id
     */
    void executeChunk(String docId);

    /**
     * 获取知识库文档分页列表
     *
     * @param request 请求参数
     * @return 响应参数
     */
    IPage<DocumentVO> listDocuments(String kbId, DocumentPageRequest request);

    /**
     * 获取知识库文档详情
     *
     * @param id 文档 id
     * @return 相应参数
     */
    DocumentVO getDocument(String id);

    /**
     * 删除知识库文档
     *
     * @param id 文档 id
     */
    void deleteDocument(String id);
}
