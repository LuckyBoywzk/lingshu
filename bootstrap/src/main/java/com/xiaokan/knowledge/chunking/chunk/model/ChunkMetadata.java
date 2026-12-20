package com.xiaokan.knowledge.chunking.chunk.model;

import com.xiaokan.knowledge.chunking.parser.model.AssetRef;
import com.xiaokan.knowledge.chunking.parser.model.Provenance;
import lombok.Builder;

import java.util.List;

/**
 * 块的结构化元数据
 *
 * @param outlinePath 章节层级路径，Excel 的 sheet 名亦走这里
 * @param assets      块内引用的图片资产
 * @param provenance  原始来源（文件、sheet）
 */
@Builder
public record ChunkMetadata(
        List<String> outlinePath,
        List<AssetRef> assets,
        Provenance provenance
) {

    public ChunkMetadata {
        outlinePath = immutableCopy(outlinePath);
        assets = immutableCopy(assets);
    }

    /**
     * 空元数据：仅用于确实没有任何结构信息的场景
     */
    public static ChunkMetadata empty() {
        return new ChunkMetadata(List.of(), List.of(), null);
    }

    private static <T> List<T> immutableCopy(List<T> source) {
        return source == null || source.isEmpty() ? List.of() : List.copyOf(source);
    }
}
