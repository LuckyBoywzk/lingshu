package com.xiaokan.knowledge.chunking.parser.model;

import java.util.List;

/**
 * 列表 Block：短列表 atomic、长列表按项分组
 * <p>
 * items 为顶层项文本，不含标记；子列表与后续段落以换行加缩进留在所属项内，
 * 标记（"- " 或 "1. "）由消费端从 1 起编号补上
 */
public record ListBlock(
        Provenance provenance,
        boolean ordered,
        List<String> items
) implements Block {
}
