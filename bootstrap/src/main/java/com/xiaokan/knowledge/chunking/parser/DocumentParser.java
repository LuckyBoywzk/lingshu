package com.xiaokan.knowledge.chunking.parser;

import com.xiaokan.knowledge.chunking.parser.model.ParsedDocument;
import com.xiaokan.knowledge.enums.FileType;

import java.util.Map;
import java.util.Set;

/**
 * 文档解析器统一接口：核心是 {@link #parseStructured}，产出含 Block 列表的 {@link ParsedDocument}
 * <p>
 * 解析器通过 {@link #supportedFileTypes()} 显式认领自己处理的文件类型，由
 * {@code DocumentParserRegistry} 在启动期建表，同一文件类型被两个解析器认领即启动失败
 */
public interface DocumentParser {

    /**
     * 解析器类型标识，取值见 {@link ParserType}
     */
    ParserType getParserType();

    /**
     * 认领清单：本解析器处理的文件类型集合，不得为空
     */
    Set<FileType> supportedFileTypes();

    /**
     * 结构化解析：产出有序的 Block 列表（标题、段落、表格、图片等）
     *
     * @param content 文件原始字节
     * @param options 解析选项，如 sourceFile（原始文件名），可为空
     */
    ParsedDocument parseStructured(byte[] content, Map<String, Object> options);
}
