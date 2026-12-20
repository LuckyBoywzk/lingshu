package com.xiaokan.knowledge.chunking.parser;

import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.knowledge.chunking.parser.model.Block;
import com.xiaokan.knowledge.chunking.parser.model.ParagraphBlock;
import com.xiaokan.knowledge.chunking.parser.model.ParsedDocument;
import com.xiaokan.knowledge.chunking.parser.model.Provenance;
import com.xiaokan.knowledge.enums.FileType;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.Tika;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Apache Tika 解析器：非结构化格式的兜底，当前承担 docx（以及 pdf 尚未接入 MinerU 前的临时路径），
 * 输出是平文本，无章节标题 / 表格结构可挖，故按 {@code \n\n+} 空行分段，只产 ParagraphBlock
 */
@Slf4j
@Component
public class TikaDocumentParser implements DocumentParser {

    private static final Tika TIKA = new Tika();

    @Override
    public ParserType getParserType() {
        return ParserType.TIKA;
    }

    @Override
    public Set<FileType> supportedFileTypes() {
        return Set.of(FileType.DOCX);
    }

    @Override
    public ParsedDocument parseStructured(byte[] content, Map<String, Object> options) {
        if (content == null || content.length == 0) {
            return ParsedDocument.of(List.of());
        }

        String text;
        try (ByteArrayInputStream is = new ByteArrayInputStream(content)) {
            text = TIKA.parseToString(is).strip();
        } catch (Exception e) {
            log.error("Tika 结构化解析失败，options: {}", options, e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "文档解析失败: " + e.getMessage());
        }

        Provenance prov = Provenance.ofFile(extractSourceFile(options));
        List<Block> blocks = new ArrayList<>();
        for (String segment : text.split("\\n{2,}")) {
            String trimmed = segment.strip();
            if (trimmed.isEmpty()) {
                continue;
            }
            blocks.add(new ParagraphBlock(prov, trimmed));
        }
        return ParsedDocument.of(blocks, Map.of("parser", getParserType().getType()));
    }

    private String extractSourceFile(Map<String, Object> options) {
        if (options == null) {
            return "";
        }
        Object v = options.get("sourceFile");
        return v == null ? "" : v.toString();
    }
}
