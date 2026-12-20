package com.xiaokan.knowledge.enums;

import lombok.Getter;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 支持上传的文件类型
 */
@Getter
public enum FileType {

    PDF("application/pdf", "pdf"),
    MARKDOWN("text/markdown", "md"),
    TXT("text/plain", "txt"),
    DOCX("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "docx"),
    XLSX("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xlsx"),
    CSV("text/csv", "csv");

    /**
     * Tika 检测出的 MIME 类型
     */
    private final String mimeType;

    /**
     * 入库存储的类型标识
     */
    private final String value;

    private static final Map<String, FileType> MIME_TYPE_MAP = Stream.of(values())
            .collect(Collectors.toMap(FileType::getMimeType, Function.identity()));

    FileType(String mimeType, String value) {
        this.mimeType = mimeType;
        this.value = value;
    }

    /**
     * 根据 MIME 类型解析文件类型，不支持的类型返回 null
     *
     * @param mimeType Tika 检测出的 MIME 类型
     * @return 文件类型，不支持时返回 null
     */
    public static FileType fromMimeType(String mimeType) {
        return MIME_TYPE_MAP.get(mimeType);
    }

    /**
     * 根据入库存储的类型标识（{@link #value}，如 "pdf"）解析文件类型，未知返回 null
     */
    public static FileType fromValue(String value) {
        if (value == null) {
            return null;
        }
        for (FileType type : values()) {
            if (type.value.equals(value)) {
                return type;
            }
        }
        return null;
    }
}
