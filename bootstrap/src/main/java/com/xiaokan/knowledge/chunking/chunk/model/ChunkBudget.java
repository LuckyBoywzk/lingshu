package com.xiaokan.knowledge.chunking.chunk.model;

/**
 * 分块预算：用户唯一可配的分块自由度
 * <p>
 * 切法由文档结构唯一决定，用户只控制体量与冗余度；per-Block 的细粒度参数（列表项上限等）不对外暴露，
 * 保持为各 chunker 的内部常量
 *
 * @param maxChars        块目标大小（字符）
 * @param overlapChars    相邻块重叠字符数，必须小于 maxChars
 * @param rowsPerChunk    表格类每块包含的数据行上限
 * @param toleranceFactor 为保完整性允许超出 maxChars 的倍数，详见 {@link #toleranceChars()}
 */
public record ChunkBudget(int maxChars, int overlapChars, int rowsPerChunk, int toleranceFactor) {

    private static final int DEFAULT_TOLERANCE_FACTOR = 3;

    private static final int DEFAULT_MAX_CHARS = 1024;

    private static final int DEFAULT_ROWS_PER_CHUNK = 50;

    /**
     * 块重叠默认取块大小的几分之一
     */
    public static final int OVERLAP_DIVISOR = 8;

    /**
     * 容忍倍数上限：乘出来的值仍受 {@link #MAX_CHARS_LIMIT} 封顶，此处只拦明显填错的量级
     */
    public static final int TOLERANCE_FACTOR_LIMIT = 8;

    /**
     * 块大小上限
     * <p>
     * 真正的硬约束是嵌入模型的输入长度，此处取一个在用模型都容得下的保守值，并在构造期就拦住，
     * 否则超长块要到嵌入那一步才炸
     */
    public static final int MAX_CHARS_LIMIT = 8192;

    /**
     * 表格每块行数上限，同样在构造期校验
     */
    public static final int ROWS_PER_CHUNK_LIMIT = 1000;

    public ChunkBudget {
        if (maxChars <= 0 || maxChars > MAX_CHARS_LIMIT) {
            throw new IllegalArgumentException("maxChars 必须落在 (0, " + MAX_CHARS_LIMIT + "] 区间，实际 " + maxChars);
        }
        if (rowsPerChunk <= 0 || rowsPerChunk > ROWS_PER_CHUNK_LIMIT) {
            throw new IllegalArgumentException("rowsPerChunk 必须落在 (0, " + ROWS_PER_CHUNK_LIMIT + "] 区间，实际 " + rowsPerChunk);
        }
        if (overlapChars < 0 || overlapChars >= maxChars) {
            throw new IllegalArgumentException("overlapChars 必须落在 [0, maxChars) 区间，实际 " + overlapChars);
        }
        if (toleranceFactor < 1 || toleranceFactor > TOLERANCE_FACTOR_LIMIT) {
            throw new IllegalArgumentException("toleranceFactor 必须落在 [1, " + TOLERANCE_FACTOR_LIMIT
                    + "] 区间，实际 " + toleranceFactor);
        }
    }

    /**
     * 给定块大小对应的默认重叠
     * <p>
     * 重叠不只为冗余，它同时是 {@link com.xiaokan.knowledge.chunking.chunk.text.TextSplitter} 回退寻找句末标点的
     * 最大距离，取小了切口会落在句子中间——1024 配 64 对中文长句就常常回退不到句号，故按块大小等比给
     */
    public static int defaultOverlapFor(int maxChars) {
        return Math.max(0, Math.min(maxChars - 1, maxChars / OVERLAP_DIVISOR));
    }

    /**
     * 系统默认预算：maxChars=1024，重叠=1024/8=128，表格 50 行/块，容忍倍数 3（最大容忍度 3072）
     */
    public static ChunkBudget defaults() {
        return new ChunkBudget(DEFAULT_MAX_CHARS, defaultOverlapFor(DEFAULT_MAX_CHARS),
                DEFAULT_ROWS_PER_CHUNK, DEFAULT_TOLERANCE_FACTOR);
    }

    /**
     * 为保完整性允许撑到的字符数：{@code maxChars} 是目标而非硬上限，切开语义单元的代价高于超出目标
     * <p>
     * 两处用它，作用在互不冲突的阶段：各 chunker 据此决定要不要切开一个 Block（表格、代码块），
     * {@code ChunkPacker} 据此决定整个章节能否不拆成一块；乘出来的值仍受 {@link #MAX_CHARS_LIMIT} 封顶
     */
    public int toleranceChars() {
        return Math.min(maxChars * toleranceFactor, MAX_CHARS_LIMIT);
    }
}
