package com.xiaokan.knowledge.chunking.parser.model;

import java.util.List;
import java.util.Map;

/**
 * 解析器统一输出：有序 Block 列表 + 文档级元数据，作为解析阶段 → 分块阶段之间的契约
 *
 * @param blocks   有序 Block 列表（标题、段落、表格等按文档原始顺序）
 * @param metadata 文档级元数据，如解析器类型、sheet 数、耗时等
 */
public record ParsedDocument(List<Block> blocks, Map<String, Object> metadata) {

    public static ParsedDocument of(List<Block> blocks) {
        return new ParsedDocument(blocks != null ? blocks : List.of(), Map.of());
    }

    public static ParsedDocument of(List<Block> blocks, Map<String, Object> metadata) {
        return new ParsedDocument(blocks != null ? blocks : List.of(), metadata != null ? metadata : Map.of());
    }
}
