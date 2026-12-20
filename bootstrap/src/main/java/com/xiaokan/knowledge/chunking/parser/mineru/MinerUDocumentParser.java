package com.xiaokan.knowledge.chunking.parser.mineru;

import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.knowledge.chunking.parser.DocumentParser;
import com.xiaokan.knowledge.chunking.parser.ParserType;
import com.xiaokan.knowledge.chunking.parser.model.ParsedDocument;
import com.xiaokan.knowledge.enums.FileType;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * MinerU 文档解析器（PDF）：走官方「本地文件批量上传解析」，上传后轮询等结果
 * <p>
 * 本地上传链路不依赖任何公网可达的源文件 URL；解析许可由本机信号量发放，
 * 压住 MinerU 侧同时在跑的任务数，配置项见 {@link MinerUProperties}
 */
@Slf4j
@Component
public class MinerUDocumentParser implements DocumentParser {

    /**
     * options 字段：文件名，写入 Provenance.sourceFile 并作为上传到 MinerU 的文件名（须带扩展名）
     */
    public static final String OPT_SOURCE_FILE = "sourceFile";

    /**
     * options 字段：文档 ID，用于资产 key 命名，不传时自动生成 UUID
     */
    public static final String OPT_DOCUMENT_ID = "documentId";

    /**
     * options 字段：图片资产上传的目标存储桶（知识库 collection 桶）
     */
    public static final String OPT_BUCKET_NAME = "bucketName";

    /**
     * ParsedDocument.metadata 字段：MinerU 分配的 batchId，排障时凭它去 MinerU 侧查任务
     */
    public static final String META_BATCH_ID = "minerU.batchId";

    /**
     * ParsedDocument.metadata 字段：zip 下载 URL
     */
    public static final String META_ZIP_URL = "minerU.zipUrl";

    private final MinerUClient minerUClient;
    private final MinerUPollingExecutor pollingExecutor;
    private final MinerUResultUnpacker resultUnpacker;
    private final MinerUProperties properties;

    /**
     * 本机解析并发信号量，启动期按配置发放许可
     */
    private Semaphore parseSemaphore;

    public MinerUDocumentParser(MinerUClient minerUClient,
                                MinerUPollingExecutor pollingExecutor,
                                MinerUResultUnpacker resultUnpacker,
                                MinerUProperties properties) {
        this.minerUClient = minerUClient;
        this.pollingExecutor = pollingExecutor;
        this.resultUnpacker = resultUnpacker;
        this.properties = properties;
    }

    @PostConstruct
    void initSemaphore() {
        parseSemaphore = new Semaphore(properties.getConcurrencyLimit());
        log.info("MinerU 解析限流初始化: maxConcurrent={}", properties.getConcurrencyLimit());
    }

    @Override
    public ParserType getParserType() {
        return ParserType.MINERU;
    }

    @Override
    public Set<FileType> supportedFileTypes() {
        return Set.of(FileType.PDF);
    }

    @Override
    public ParsedDocument parseStructured(byte[] content, Map<String, Object> options) {
        if (content == null || content.length == 0) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "MinerU 解析输入字节为空");
        }

        boolean acquired = false;
        try {
            acquired = parseSemaphore.tryAcquire(properties.getMaxWaitSeconds(), TimeUnit.SECONDS);
            if (!acquired) {
                throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "MinerU 解析任务过多，请稍后重试");
            }
            return doParseStructured(content, options);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "MinerU 获取解析许可被中断");
        } finally {
            if (acquired) {
                parseSemaphore.release();
            }
        }
    }

    private ParsedDocument doParseStructured(byte[] content, Map<String, Object> options) {
        String sourceFile = extractString(options, OPT_SOURCE_FILE, "");
        String documentId = extractString(options, OPT_DOCUMENT_ID, UUID.randomUUID().toString());
        // 上传到 MinerU 的文件名必须带扩展名，MinerU 靠它识别格式
        String uploadName = sourceFile.isBlank() ? "doc-" + documentId + ".pdf" : sourceFile;

        // 1. 申请上传链接，只提交元信息、不带 url
        BatchSubmitRequest request = new BatchSubmitRequest(
                uploadName, documentId,
                properties.isOcr(), properties.isEnableTable(), properties.isEnableFormula(),
                properties.getLanguage());
        BatchUploadTicket ticket = minerUClient.requestUpload(request);

        // 2. 把源文件字节直接 PUT 上传到 MinerU OSS
        minerUClient.uploadFile(ticket.uploadUrl(), content);
        log.info("MinerU 源文件上传完毕 documentId={} batchId={}", documentId, ticket.batchId());

        // 3. 阻塞等待完成，上传动作本身就触发 MinerU 提交解析，无需再调提交接口
        MinerUStatus status;
        try {
            status = pollingExecutor
                    .submitAndAwait(ticket.batchId(), Duration.ofSeconds(properties.getTimeoutSeconds()))
                    .get(properties.getTimeoutSeconds() + 30, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "MinerU 等待被中断 batchId=" + ticket.batchId());
        } catch (java.util.concurrent.ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException re) {
                throw re;
            }
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(),
                    "MinerU 等待异常 batchId=" + ticket.batchId() + ": " + cause.getMessage());
        } catch (java.util.concurrent.TimeoutException e) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(),
                    "MinerU 等待超时(包含调度缓冲) batchId=" + ticket.batchId());
        }

        // 4. 下载 zip
        byte[] zipBytes = minerUClient.downloadZip(status.zipUrl());

        // 5. 解包为 ParsedDocument（图片上传到知识库桶换取可访问 URL）
        ParsedDocument parsed = resultUnpacker.unpack(zipBytes, sourceFile, documentId,
                extractString(options, OPT_BUCKET_NAME, ""));

        // 6. batchId + zipUrl 注入 metadata，供下游持久化后排障
        Map<String, Object> mergedMeta = new HashMap<>(parsed.metadata() == null ? Map.of() : parsed.metadata());
        mergedMeta.put(META_BATCH_ID, ticket.batchId());
        mergedMeta.put(META_ZIP_URL, status.zipUrl());
        mergedMeta.put("parser", getParserType().getType());

        return ParsedDocument.of(parsed.blocks(), mergedMeta);
    }

    private static String extractString(Map<String, Object> options, String key, String defaultValue) {
        if (options == null) {
            return defaultValue;
        }
        Object v = options.get(key);
        return (v == null || v.toString().isBlank()) ? defaultValue : v.toString();
    }
}
