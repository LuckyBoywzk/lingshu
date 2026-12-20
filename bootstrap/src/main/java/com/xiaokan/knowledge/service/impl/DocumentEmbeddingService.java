package com.xiaokan.knowledge.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.knowledge.dao.entity.DocumentChunkDO;
import com.xiaokan.knowledge.dao.entity.EmbeddingDO;
import com.xiaokan.knowledge.dao.mapper.DocumentChunkMapper;
import com.xiaokan.knowledge.dao.mapper.EmbeddingMapper;
import com.xiaokan.rag.properties.EmbeddingProperties;
import com.xiaokan.llm.EmbeddingClient;
import com.xiaokan.llm.client.OpenAiCompatEmbeddingClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 文档分块向量化服务：分块完成后把各块的向量文本批量向量化并写入全局向量表 t_embedding
 * <p>
 * 同一知识库内文档入库与查询必须使用相同的 embedding 模型（知识库级配置优先于全局配置），
 * 避免跨模型向量语义空间不匹配导致检索失效
 */
@Slf4j
@Component
public class DocumentEmbeddingService {

    private final EmbeddingProperties properties;
    private final DocumentChunkMapper documentChunkMapper;
    private final EmbeddingMapper embeddingMapper;

    public DocumentEmbeddingService(EmbeddingProperties properties,
                                    DocumentChunkMapper documentChunkMapper,
                                    EmbeddingMapper embeddingMapper) {
        this.properties = properties;
        this.documentChunkMapper = documentChunkMapper;
        this.embeddingMapper = embeddingMapper;
    }

    /**
     * 向量化是否可用（配置是否齐全），不可用时调用方可降级跳过
     */
    public boolean isConfigured() {
        return StringUtils.hasText(properties.getBaseUrl())
                && StringUtils.hasText(properties.getApiKey())
                && StringUtils.hasText(properties.getModel());
    }

    /**
     * 向量化指定文档的全部分块并批量写入 t_embedding
     * <p>
     * 先按文档清掉旧向量（重新分块场景），再按 batchSize 分批调用向量化接口；
     * token_count 顺带回填为向量文本长度（无本地分词器的近似值）
     *
     * @param docId           文档 ID
     * @param knowledgeBaseId 知识库 ID
     * @param kbModel         知识库级嵌入模型标识，空则回落全局默认
     */
    public void embedDocument(String docId, String knowledgeBaseId, String kbModel) {
        List<DocumentChunkDO> chunks = documentChunkMapper.selectList(
                Wrappers.lambdaQuery(DocumentChunkDO.class)
                        .eq(DocumentChunkDO::getDocumentId, docId)
                        .orderByAsc(DocumentChunkDO::getChunkIndex));
        if (chunks.isEmpty()) {
            return;
        }

        // 先清旧向量：chunk_id 是 t_embedding 主键，重建时逐 chunk 覆盖写入即可，但文档级先清更省心
        List<String> chunkIds = chunks.stream().map(DocumentChunkDO::getId).toList();
        for (String chunkId : chunkIds) {
            embeddingMapper.deleteById(chunkId);
        }

        String model = StringUtils.hasText(kbModel) ? kbModel : properties.getModel();
        EmbeddingClient client = new OpenAiCompatEmbeddingClient(
                properties.getBaseUrl(), properties.getApiKey(), model, properties.getDimensions());

        int batchSize = Math.max(1, properties.getBatchSize() == null ? 16 : properties.getBatchSize());
        List<EmbeddingDO> pending = new ArrayList<>(chunks.size());

        for (int start = 0; start < chunks.size(); start += batchSize) {
            List<DocumentChunkDO> batch = chunks.subList(start, Math.min(start + batchSize, chunks.size()));
            List<String> texts = batch.stream()
                    .map(chunk -> chunk.getEmbeddingText() != null ? chunk.getEmbeddingText() : chunk.getContent())
                    .toList();
            List<float[]> vectors = client.embed(texts);

            for (int i = 0; i < batch.size(); i++) {
                DocumentChunkDO chunk = batch.get(i);
                float[] vector = vectors.get(i);
                pending.add(EmbeddingDO.builder()
                        .chunkId(chunk.getId())
                        .knowledgeBaseId(knowledgeBaseId)
                        .embedding(toVectorLiteral(vector))
                        .build());
                // 近似 token 数：中文场景约 1 token ≈ 1.5~2 字符，此处仅作参考值
                int tokenCount = Math.round((chunk.getEmbeddingText() != null
                        ? chunk.getEmbeddingText() : chunk.getContent()).length() / 1.7f);
                DocumentChunkDO update = new DocumentChunkDO();
                update.setId(chunk.getId());
                update.setTokenCount(tokenCount);
                documentChunkMapper.updateById(update);
            }
        }

        for (EmbeddingDO embedding : pending) {
            embeddingMapper.insert(embedding);
        }
        log.info("文档向量化完成 docId={} model={} chunks={}", docId, model, chunks.size());
    }

    /**
     * float[] 转 pgvector 字面量（"[0.1,0.2,...]"），
     * 配合 JDBC url 的 stringtype=unspecified 由服务端隐式转型写入 vector(1024) 列
     */
    private String toVectorLiteral(float[] vector) {
        StringBuilder sb = new StringBuilder(vector.length * 10);
        sb.append('[');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(vector[i]);
        }
        sb.append(']');
        return sb.toString();
    }
}
