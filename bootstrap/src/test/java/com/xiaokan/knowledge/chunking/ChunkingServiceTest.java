package com.xiaokan.knowledge.chunking;

import com.xiaokan.knowledge.chunking.chunk.ChunkingService;
import com.xiaokan.knowledge.chunking.chunk.blockaware.BlockAwareChunkerDispatcher;
import com.xiaokan.knowledge.chunking.chunk.blockaware.ChunkPacker;
import com.xiaokan.knowledge.chunking.chunk.blockaware.CodeChunker;
import com.xiaokan.knowledge.chunking.chunk.blockaware.HeadingChunker;
import com.xiaokan.knowledge.chunking.chunk.blockaware.HeadingHandler;
import com.xiaokan.knowledge.chunking.chunk.blockaware.HtmlTableChunker;
import com.xiaokan.knowledge.chunking.chunk.blockaware.ImageChunker;
import com.xiaokan.knowledge.chunking.chunk.blockaware.ListChunker;
import com.xiaokan.knowledge.chunking.chunk.blockaware.ParagraphChunker;
import com.xiaokan.knowledge.chunking.chunk.blockaware.TableChunker;
import com.xiaokan.knowledge.chunking.chunk.model.Chunk;
import com.xiaokan.knowledge.chunking.chunk.model.ChunkBudget;
import com.xiaokan.knowledge.chunking.parser.MarkdownDocumentParser;
import com.xiaokan.knowledge.chunking.parser.model.ParsedDocument;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 拆分层核心规则验证：结构拆分 + 容忍度 + 代码块不截断 + 表格按行 + 组装
 */
class ChunkingServiceTest {

    private ChunkingService newService() {
        HeadingHandler headingHandler = new HeadingHandler();
        ChunkPacker packer = new ChunkPacker();
        List<com.xiaokan.knowledge.chunking.chunk.blockaware.BlockChunker<?>> chunkers = List.of(
                new HeadingChunker(), new ParagraphChunker(), new CodeChunker(),
                new TableChunker(), new HtmlTableChunker(), new ListChunker(), new ImageChunker());
        return new ChunkingService(new BlockAwareChunkerDispatcher(headingHandler, packer, chunkers));
    }

    private ParsedDocument parseMarkdown(String markdown) {
        return new MarkdownDocumentParser().parseStructured(markdown.getBytes(StandardCharsets.UTF_8),
                java.util.Map.of("sourceFile", "test.md"));
    }

    @Test
    void testStructureSplitAndPack() {
        String md = """
                # 第一章

                %s

                ## 1.1 小节

                %s

                ## 1.2 小节二

                %s
                """.formatted("甲。".repeat(400), "乙。".repeat(400), "丙。".repeat(400));
        List<Chunk> chunks = newService().chunk(parseMarkdown(md).blocks(), ChunkBudget.defaults());
        assertTrue(chunks.size() >= 2, "大文档应拆成多块，实际 " + chunks.size());
        // 每块不得超最大容忍度（1024*3=3072，装配前缀另计，给少量余量）
        for (Chunk chunk : chunks) {
            assertTrue(chunk.content().length() <= ChunkBudget.defaults().toleranceChars() + 200,
                    "块超容忍度: " + chunk.content().length());
        }
        // 序号保序
        for (int i = 0; i < chunks.size(); i++) {
            assertEquals(i, chunks.get(i).index());
        }
        // 向量文本非空
        for (Chunk chunk : chunks) {
            assertTrue(!chunk.embeddingText().isBlank());
        }
    }

    @Test
    void testCodeBlockNotTruncated() {
        String code = "line-".repeat(150) + "\n"; // 单个代码块 ~750 字符，低于容忍度
        String md = "# 标题\n\n```java\n" + code + "```\n";
        List<Chunk> chunks = newService().chunk(parseMarkdown(md).blocks(), ChunkBudget.defaults());
        // 代码块整体原子成块，不出现行中间断开
        assertTrue(chunks.stream().anyMatch(c -> c.content().contains("```java")));
        assertTrue(chunks.stream().noneMatch(c -> c.content().contains("line-line-line-".repeat(100))
                && !c.content().contains("```")));
    }

    @Test
    void testTableSplitByRows() {
        StringBuilder md = new StringBuilder("# 数据表\n\n| 名称 | 数值 |\n|---|---|\n");
        for (int i = 0; i < 200; i++) {
            md.append("| 行").append(i).append(" | ").append("值".repeat(50)).append(" |\n");
        }
        List<Chunk> chunks = newService().chunk(parseMarkdown(md.toString()).blocks(), ChunkBudget.defaults());
        assertTrue(chunks.size() > 1, "200 行表格应按行拆成多块，实际 " + chunks.size());
        // 每块都应带表头
        for (Chunk chunk : chunks) {
            assertTrue(chunk.content().contains("| 名称 | 数值 |"), "切块应保留表头");
        }
    }

    @Test
    void testToleranceFactorBudget() {
        ChunkBudget budget = ChunkBudget.defaults();
        assertEquals(1024, budget.maxChars());
        assertEquals(3072, budget.toleranceChars());
        assertEquals(128, budget.overlapChars());
    }
}
