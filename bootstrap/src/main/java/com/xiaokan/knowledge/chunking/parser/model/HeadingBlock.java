package com.xiaokan.knowledge.chunking.parser.model;

/**
 * 标题 Block：自身不产 chunk，只累积进后续 chunk 的章节路径（outlinePath）
 *
 * @param level 标题级别，1-6
 */
public record HeadingBlock(
        Provenance provenance,
        int level,
        String text
) implements Block {
}
