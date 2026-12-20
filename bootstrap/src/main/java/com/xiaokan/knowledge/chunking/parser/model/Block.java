package com.xiaokan.knowledge.chunking.parser.model;

/**
 * 结构化解析产物的统一基类：解析器输出到分块阶段之间的内存中间表示，仅存活于解析阶段
 * <p>
 * sealed 保证编译期穷举，新增 Block 类型时所有 switch 必须显式处理；Block 只描述内容本身，
 * 章节路径由分块阶段的 HeadingHandler 在遍历时累积进 ChunkContext，入库的展示文本由各 chunker 在切分阶段渲染；
 * 全程无序列化出入口，故不带 Jackson 多态注解
 */
public sealed interface Block
        permits HeadingBlock, ParagraphBlock, TableBlock, HtmlTableBlock, ImageBlock, CodeBlock, ListBlock {

    /**
     * 来源信息：文件、sheet 等，供排障时定位原始文档位置
     */
    Provenance provenance();
}
