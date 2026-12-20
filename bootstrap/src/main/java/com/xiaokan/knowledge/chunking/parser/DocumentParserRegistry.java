package com.xiaokan.knowledge.chunking.parser;

import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.knowledge.enums.FileType;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 解析器注册表：FileType → 解析器，启动期建表，同一文件类型被两个解析器认领即启动失败
 * <p>
 * 查找失败显式报错，不静默兜底到某个通用解析器产出垃圾文本；PDF 的解析器（MinerU）接入后自行认领即可
 */
@Slf4j
@Component
public class DocumentParserRegistry {

    /**
     * 精确表：文件类型 → 解析器
     */
    private final Map<FileType, DocumentParser> registry = new EnumMap<>(FileType.class);

    public DocumentParserRegistry(List<DocumentParser> parsers) {
        for (DocumentParser parser : parsers) {
            var types = parser.supportedFileTypes();
            if (types == null || types.isEmpty()) {
                throw new IllegalStateException("解析器未声明任何文件类型认领：" + parser.getParserType());
            }
            for (FileType type : types) {
                DocumentParser previous = registry.put(type, parser);
                if (previous != null && previous != parser) {
                    throw new IllegalStateException(String.format(
                            "解析器路由键冲突：文件类型=%s 同时被 %s 与 %s 认领，请显式区分",
                            type, previous.getParserType(), parser.getParserType()));
                }
            }
        }
    }

    @PostConstruct
    public void logReady() {
        log.info("文档解析器注册表就绪：{}", registry);
    }

    /**
     * 按文件类型查找解析器，认不出来就报错，不塞给某个通用解析器产出垃圾文本
     */
    public DocumentParser require(FileType fileType) {
        DocumentParser parser = registry.get(fileType);
        if (parser == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(),
                    "不支持的文件类型：" + fileType.getValue() + "，暂无对应解析器");
        }
        return parser;
    }
}
