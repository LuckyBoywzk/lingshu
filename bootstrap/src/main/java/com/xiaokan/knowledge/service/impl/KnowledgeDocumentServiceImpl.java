package com.xiaokan.knowledge.service.impl;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.knowledge.chunking.chunk.ChunkingService;
import com.xiaokan.knowledge.chunking.chunk.model.Chunk;
import com.xiaokan.knowledge.chunking.chunk.model.ChunkBudget;
import com.xiaokan.knowledge.chunking.parser.DocumentParserRegistry;
import com.xiaokan.knowledge.chunking.parser.model.ParsedDocument;
import com.xiaokan.knowledge.controller.request.DocumentPageRequest;
import com.xiaokan.knowledge.controller.request.DocumentUploadRequest;
import com.xiaokan.knowledge.controller.vo.DocumentVO;
import com.xiaokan.knowledge.dao.entity.DocumentChunkDO;
import com.xiaokan.knowledge.dao.mapper.DocumentChunkMapper;
import com.xiaokan.knowledge.dao.mapper.VectorMapper;
import com.xiaokan.knowledge.dto.FileUploadResult;
import com.xiaokan.knowledge.dao.entity.DocumentDO;
import com.xiaokan.knowledge.dao.entity.KnowledgeBaseDO;
import com.xiaokan.knowledge.dao.mapper.DocumentMapper;
import com.xiaokan.knowledge.dao.mapper.KnowledgeBaseMapper;
import com.xiaokan.knowledge.enums.ChunkStatus;
import com.xiaokan.knowledge.enums.FileType;
import com.xiaokan.knowledge.properties.KnowledgeProperties;
import com.xiaokan.rag.core.storage.FileStorageService;
import com.xiaokan.knowledge.service.KnowledgeDocumentService;
import com.xiaokan.mq.producer.MessageQueueProducer;
import com.xiaokan.rag.core.vector.VectorStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.Tika;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeDocumentServiceImpl implements KnowledgeDocumentService {

    private static final Tika TIKA = new Tika();
    private final KnowledgeBaseMapper knowledgeBaseMapper;
    private final DocumentMapper documentMapper;
    private final DocumentChunkMapper documentChunkMapper;
    private final FileStorageService fileStorageService;
    private final MessageQueueProducer messageQueueProducer;
    private final DocumentParserRegistry documentParserRegistry;
    private final ChunkingService chunkingService;
    private final KnowledgeProperties knowledgeProperties;
    private final DocumentEmbeddingService documentEmbeddingService;
    private final VectorStorageService vectorStorageService;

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
        // CAS 状态流转：processing 中的文档拒绝重复触发（pending/failed/completed 均允许重新分块）
        int updated = documentMapper.update(null,
                Wrappers.lambdaUpdate(DocumentDO.class)
                        .set(DocumentDO::getStatus, ChunkStatus.PROCESSING.getValue())
                        .eq(DocumentDO::getId, docId)
                        .ne(DocumentDO::getStatus, ChunkStatus.PROCESSING.getValue()));
        if (updated == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "文档正在分块处理中，请勿重复触发");
        }

        messageQueueProducer.send(topic, docId);
    }

    @Override
    public void executeChunk(String docId) {
        DocumentDO docDO = documentMapper.selectById(docId);
        if (docDO == null) {
            log.warn("分块消息对应文档不存在，跳过 docId={}", docId);
            return;
        }
        // 消费端状态兜底：非 processing 状态的消息视为过期/重复，直接跳过
        if (!ChunkStatus.PROCESSING.getValue().equals(docDO.getStatus())) {
            log.warn("文档状态非 processing，跳过分块消息 docId={} status={}", docId, docDO.getStatus());
            return;
        }

        try {
            runChunkTask(docDO);
        } catch (Exception e) {
            log.error("文档分块失败 docId={}", docId, e);
            markFailed(docId, e.getMessage());
        }
    }

    /**
     * 分块流水线：rustfs 拉文件 → 解析 → 结构感知拆分 → 批量写 t_document_chunk → 回填状态
     */
    private void runChunkTask(DocumentDO docDO) {
        KnowledgeBaseDO kbDO = knowledgeBaseMapper.selectById(docDO.getKnowledgeBaseId());
        if (kbDO == null) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "所属知识库不存在 docId=" + docDO.getId());
        }
        FileType fileType = FileType.fromValue(docDO.getFileType());
        if (fileType == null) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "不支持的文件类型 " + docDO.getFileType());
        }

        // 1. 拉源文件字节
        byte[] content = fileStorageService.download(docDO.getStorageKey(), kbDO.getCollectionName());

        // 2. 解析为结构化 Block 列表
        Map<String, Object> options = Map.of(
                "sourceFile", docDO.getName() == null ? "" : docDO.getName(),
                "documentId", docDO.getId(),
                "bucketName", kbDO.getCollectionName()
        );
        ParsedDocument parsed = documentParserRegistry.require(fileType).parseStructured(content, options);

        // 3. 结构感知拆分
        List<Chunk> chunks = chunkingService.chunk(parsed.blocks(), resolveBudget(docDO.getChunkConfig()));

        // 4. 先清旧块（重新分块场景），再批量写入
        documentChunkMapper.delete(Wrappers.lambdaQuery(DocumentChunkDO.class)
                .eq(DocumentChunkDO::getDocumentId, docDO.getId()));
        List<DocumentChunkDO> chunkDOList = chunks.stream()
                .map(chunk -> DocumentChunkDO.builder()
                        .documentId(docDO.getId())
                        .knowledgeBaseId(docDO.getKnowledgeBaseId())
                        .chunkIndex(chunk.index())
                        .content(chunk.content())
                        .embeddingText(chunk.embeddingText())
                        .build())
                .toList();
        documentChunkMapper.insert(chunkDOList);

        // 5. 向量化批量入库：embedding 服务未配置时降级跳过（分块结果保留，向量可后续重建）
        if (documentEmbeddingService.isConfigured()) {
            documentEmbeddingService.embedDocument(docDO.getId(), docDO.getKnowledgeBaseId(), kbDO.getEmbeddingModel());
        } else {
            log.warn("embedding 服务未配置（rag.embedding.base-url/api-key/model），跳过向量化 docId={}", docDO.getId());
        }

        // 6. 回填状态
        documentMapper.update(null, Wrappers.lambdaUpdate(DocumentDO.class)
                .set(DocumentDO::getChunkCount, chunks.size())
                .set(DocumentDO::getStatus, ChunkStatus.COMPLETED.getValue())
                .set(DocumentDO::getErrorMsg, null)
                .eq(DocumentDO::getId, docDO.getId()));
        log.info("文档分块完成 docId={} blocks={} chunks={}",
                docDO.getId(), parsed.blocks().size(), chunks.size());
    }

    /**
     * 解析 chunk_config jsonb 为分块预算：文档级配置优先，缺项回落系统默认配置；
     * 非法值（超上限等）整体回落默认预算，不让一条文档配置卡死分块
     */
    private ChunkBudget resolveBudget(String chunkConfig) {
        int maxChars = knowledgeProperties.getChunkSize();
        int overlap = knowledgeProperties.getOverlap();
        int toleranceFactor = knowledgeProperties.getTolerance();
        int rowsPerChunk = knowledgeProperties.getRowsPerChunk();
        if (chunkConfig != null && !chunkConfig.isBlank()) {
            try {
                JSONObject config = JSONUtil.parseObj(chunkConfig);
                maxChars = config.getInt("chunkSize", maxChars);
                overlap = config.getInt("overlap", overlap);
                toleranceFactor = config.getInt("tolerance", toleranceFactor);
            } catch (Exception e) {
                log.warn("chunk_config 解析失败，回落默认预算 config={}", chunkConfig, e);
            }
        }
        try {
            return new ChunkBudget(maxChars, overlap, rowsPerChunk, toleranceFactor);
        } catch (IllegalArgumentException e) {
            log.warn("chunk_config 非法，回落默认预算 config={}: {}", chunkConfig, e.getMessage());
            return ChunkBudget.defaults();
        }
    }

    private void markFailed(String docId, String errorMsg) {
        String safe = errorMsg == null ? "未知错误" : errorMsg;
        if (safe.length() > 512) {
            safe = safe.substring(0, 512);
        }
        documentMapper.update(null, Wrappers.lambdaUpdate(DocumentDO.class)
                .set(DocumentDO::getStatus, ChunkStatus.FAILED.getValue())
                .set(DocumentDO::getErrorMsg, safe)
                .eq(DocumentDO::getId, docId));
    }

    @Override
    public IPage<DocumentVO> listDocuments(String kbId, DocumentPageRequest request) {
        Page<DocumentDO> page = new Page<>(request.getCurrent(), request.getSize());
        Page<DocumentDO> selectPage = documentMapper.selectPage(page,
                Wrappers.lambdaQuery(DocumentDO.class)
                        .eq(DocumentDO::getKnowledgeBaseId, kbId)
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
        DocumentDO docDO = documentMapper.selectById(id);
        if (docDO == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "文档不存在，无法进行删除");
        }
        KnowledgeBaseDO kbDO = knowledgeBaseMapper.selectById(docDO.getKnowledgeBaseId());
        if (kbDO == null) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "知识库数据异常，无法进行删除");
        }

        // 删除文档向量数据
        List<DocumentChunkDO> chunks = documentChunkMapper.selectList(
                Wrappers.lambdaQuery(DocumentChunkDO.class)
                        .eq(DocumentChunkDO::getDocumentId, id)
        );
        List<String> chunkIdList = chunks.stream()
                .map(DocumentChunkDO::getId)
                .toList();
        vectorStorageService.deleteByChunkIds(chunkIdList);

        // 删除文档分块数据
        documentChunkMapper.deleteByIds(chunkIdList);

        // 删除文档数据
        documentMapper.deleteById(id);

        // 删除文件
        fileStorageService.deleteFile(docDO.getStorageKey(), kbDO.getCollectionName());
    }
}
