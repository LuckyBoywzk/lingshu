package com.xiaokan.knowledge.service.impl;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.knowledge.controller.request.DocumentPageRequest;
import com.xiaokan.knowledge.controller.request.DocumentUploadRequest;
import com.xiaokan.knowledge.controller.vo.DocumentVO;
import com.xiaokan.knowledge.dto.FileUploadResult;
import com.xiaokan.knowledge.dao.entity.DocumentDO;
import com.xiaokan.knowledge.dao.entity.KnowledgeBaseDO;
import com.xiaokan.knowledge.dao.mapper.DocumentMapper;
import com.xiaokan.knowledge.dao.mapper.KnowledgeBaseMapper;
import com.xiaokan.knowledge.enums.ChunkStatus;
import com.xiaokan.knowledge.enums.FileType;
import com.xiaokan.knowledge.service.FileStorageService;
import com.xiaokan.knowledge.service.KnowledgeDocumentService;
import com.xiaokan.mq.producer.MessageQueueProducer;
import lombok.RequiredArgsConstructor;
import org.apache.tika.Tika;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;

@Service
@RequiredArgsConstructor
public class KnowledgeDocumentServiceImpl implements KnowledgeDocumentService {

    private static final Tika TIKA = new Tika();
    private final KnowledgeBaseMapper knowledgeBaseMapper;
    private final DocumentMapper documentMapper;
    private final FileStorageService fileStorageService;
    private final MessageQueueProducer messageQueueProducer;

    @Value("knowledge-document-chunk_topic")
    private String topic;

    @Override
    public DocumentVO upload(String kbId, MultipartFile file, DocumentUploadRequest request) {
        KnowledgeBaseDO kbDO = knowledgeBaseMapper.selectById(kbId);
        if (kbDO == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "知识库不存在，无法上传");
        }

        FileType fileType;
        String originalFilename = file.getOriginalFilename();
        // 校验文件类型
        try (InputStream is = file.getInputStream()) {
            String detectedContentType = TIKA.detect(is, originalFilename);
            fileType = FileType.fromMimeType(detectedContentType);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "文件类型校验失败");
        }
        if (fileType == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "不支持的文件类型");
        }

        // 上传文件
        FileUploadResult uploadResult = fileStorageService.upload(file, kbDO.getCollectionName());

        DocumentDO docDO = DocumentDO.builder()
                .knowledgeBaseId(kbId)
                .name(originalFilename)
                .storageKey(uploadResult.key())
                .fileType(fileType.getValue())
                .fileSize(file.getSize())
                .chunkConfig(JSONUtil.createObj()
                        .set("chunkSize", request.getChunkSize())
                        .set("overlap", request.getOverlap())
                        .set("tolerance", request.getTolerance())
                        .toString())
                .status(ChunkStatus.PENDING.getValue())
                .build();
        documentMapper.insert(docDO);
        return DocumentVO.builder()
                .id(docDO.getId())
                .knowledgeBaseId(docDO.getKnowledgeBaseId())
                .name(docDO.getName())
                .storageKey(docDO.getStorageKey())
                .fileType(docDO.getFileType())
                .fileSize(docDO.getFileSize())
                .chunkConfig(docDO.getChunkConfig())
                .chunkCount(docDO.getChunkCount())
                .status(docDO.getStatus())
                .createTime(docDO.getCreateTime())
                .updateTime(docDO.getUpdateTime())
                .build();
    }

    @Override
    public void startChunk(String docId) {
        DocumentDO docDO = documentMapper.selectById(docId);
        if (docDO == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "文档不存在");
        }

        messageQueueProducer.send(topic, docId);
    }

    @Override
    public IPage<DocumentVO> listDocuments(DocumentPageRequest request) {
        Page<DocumentDO> page = new Page<>(request.getCurrent(), request.getSize());
        Page<DocumentDO> selectPage = documentMapper.selectPage(page,
                Wrappers.lambdaQuery(DocumentDO.class)
                        .like(DocumentDO::getName, request.getKeyword())
                        .orderByDesc(DocumentDO::getCreateTime)
        );
        return selectPage.convert(docDO -> DocumentVO.builder()
                .id(docDO.getId())
                .knowledgeBaseId(docDO.getKnowledgeBaseId())
                .name(docDO.getName())
                .storageKey(docDO.getStorageKey())
                .fileType(docDO.getFileType())
                .fileSize(docDO.getFileSize())
                .chunkConfig(docDO.getChunkConfig())
                .chunkCount(docDO.getChunkCount())
                .status(docDO.getStatus())
                .createTime(docDO.getCreateTime())
                .updateTime(docDO.getUpdateTime())
                .build());
    }

    @Override
    public DocumentVO getDocument(String id) {
        DocumentDO docDO = documentMapper.selectById(id);
        return DocumentVO.builder()
                .id(docDO.getId())
                .knowledgeBaseId(docDO.getKnowledgeBaseId())
                .name(docDO.getName())
                .storageKey(docDO.getStorageKey())
                .fileType(docDO.getFileType())
                .fileSize(docDO.getFileSize())
                .chunkConfig(docDO.getChunkConfig())
                .chunkCount(docDO.getChunkCount())
                .status(docDO.getStatus())
                .createTime(docDO.getCreateTime())
                .updateTime(docDO.getUpdateTime())
                .build();
    }

    @Override
    public void deleteDocument(String id) {
        int row = documentMapper.deleteById(id);
        if (row <= 0) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }

        DocumentDO docDO = documentMapper.selectById(id);
        KnowledgeBaseDO kbDO = knowledgeBaseMapper.selectById(docDO.getKnowledgeBaseId());
        fileStorageService.deleteFile(docDO.getStorageKey(), kbDO.getCollectionName());
    }
}
