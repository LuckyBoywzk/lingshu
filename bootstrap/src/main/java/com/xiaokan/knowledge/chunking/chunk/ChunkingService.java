package com.xiaokan.knowledge.chunking.chunk;

import com.xiaokan.knowledge.chunking.chunk.blockaware.BlockAwareChunkerDispatcher;
import com.xiaokan.knowledge.chunking.chunk.model.Chunk;
import com.xiaokan.knowledge.chunking.chunk.model.ChunkBudget;
import com.xiaokan.knowledge.chunking.parser.model.Block;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 分块入口：解析产出的 Block 列表 → 成品块
 * <p>
 * 按预算把 Block 交给结构感知调度器：结构拆分 → 节边界打包 → 统一装配，切法由文档结构唯一决定
 */
@Service
@RequiredArgsConstructor
public class ChunkingService {

    private final BlockAwareChunkerDispatcher blockAwareChunkerDispatcher;

    /**
     * 切分为块列表，序号从 0 单调递增，无可切内容时返回空列表
     */
    public List<Chunk> chunk(List<Block> blocks, ChunkBudget budget) {
        if (blocks == null || blocks.isEmpty()) {
            return List.of();
        }
        return blockAwareChunkerDispatcher.dispatch(blocks, budget);
    }
}
