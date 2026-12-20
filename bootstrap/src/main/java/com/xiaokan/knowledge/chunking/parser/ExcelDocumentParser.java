package com.xiaokan.knowledge.chunking.parser;

import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.knowledge.chunking.parser.excel.ExcelTableNormalizer;
import com.xiaokan.knowledge.chunking.parser.model.Block;
import com.xiaokan.knowledge.chunking.parser.model.HeadingBlock;
import com.xiaokan.knowledge.chunking.parser.model.ParsedDocument;
import com.xiaokan.knowledge.chunking.parser.model.Provenance;
import com.xiaokan.knowledge.chunking.parser.model.TableBlock;
import com.xiaokan.knowledge.enums.FileType;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Excel 文档解析器（Apache POI）
 * <p>
 * 单元格规范化交给 {@link ExcelTableNormalizer}：合并单元格展开填充、多行表头展平拼接、
 * 超链接内联为 {@code [text](url)}、公式求值并在失败时回退缓存值或公式字符串。
 * 每个可见 sheet 产出一个承载 sheet 名的 HeadingBlock + 一个 TableBlock
 */
@Slf4j
@Component
public class ExcelDocumentParser implements DocumentParser {

    public static final String OPT_SOURCE_FILE = "sourceFile";
    public static final String OPT_HEADER_ROWS = "headerRows";

    private static final int DEFAULT_HEADER_ROWS = 1;

    @Override
    public ParserType getParserType() {
        return ParserType.EXCEL;
    }

    @Override
    public Set<FileType> supportedFileTypes() {
        return Set.of(FileType.XLSX);
    }

    @Override
    public ParsedDocument parseStructured(byte[] content, Map<String, Object> options) {
        if (content == null || content.length == 0) {
            return ParsedDocument.of(List.of());
        }

        String sourceFile = extractString(options);
        int headerRows = extractInt(options);

        List<Block> blocks = new ArrayList<>();
        int totalSheets;

        try (ByteArrayInputStream is = new ByteArrayInputStream(content);
             Workbook workbook = WorkbookFactory.create(is)) {

            DataFormatter formatter = new DataFormatter();
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();

            totalSheets = workbook.getNumberOfSheets();
            for (int i = 0; i < totalSheets; i++) {
                if (workbook.isSheetHidden(i) || workbook.isSheetVeryHidden(i)) {
                    log.info("跳过隐藏 sheet[{}]，不纳入解析结果", workbook.getSheetName(i));
                    continue;
                }
                Sheet sheet = workbook.getSheetAt(i);
                blocks.addAll(buildSheetBlocks(sheet, sourceFile, headerRows, formatter, evaluator));
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Excel 解析失败，文件大小: {} bytes", content.length, e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "Excel 解析失败: " + e.getMessage());
        }

        return ParsedDocument.of(blocks, Map.of(
                "parser", getParserType().getType(),
                "totalSheets", totalSheets,
                // 只数表格：每个 sheet 还额外产一个承载 sheet 名的 HeadingBlock
                "parsedTables", blocks.stream().filter(TableBlock.class::isInstance).count(),
                "headerRows", headerRows
        ));
    }

    /**
     * 规范化 sheet 为单张表，产出 0 或 2 个 Block
     * <p>
     * sheet 名走 {@code HeadingBlock}：H1 的顶级重置语义正好是 sheet 之间的关系，
     * 分块阶段维护章节路径后，sheet 名自然落到向量文本前缀
     */
    private List<Block> buildSheetBlocks(Sheet sheet, String sourceFile, int headerRows,
                                         DataFormatter formatter, FormulaEvaluator evaluator) {
        ExcelTableNormalizer.NormalizedTable table = ExcelTableNormalizer.normalize(sheet, formatter, evaluator, headerRows);
        if (table.isEmpty()) {
            log.debug("Sheet [{}] 为空，跳过", sheet.getSheetName());
            return List.of();
        }

        Provenance prov = Provenance.ofExcelCell(sourceFile, sheet.getSheetName());
        return List.of(
                new HeadingBlock(prov, 1, sheet.getSheetName()),
                new TableBlock(prov, table.headers(), table.rows())
        );
    }

    private static String extractString(Map<String, Object> options) {
        if (options == null) {
            return "";
        }
        Object v = options.get(ExcelDocumentParser.OPT_SOURCE_FILE);
        return v == null ? "" : v.toString();
    }

    private static int extractInt(Map<String, Object> options) {
        if (options == null) {
            return ExcelDocumentParser.DEFAULT_HEADER_ROWS;
        }
        Object v = options.get(ExcelDocumentParser.OPT_HEADER_ROWS);
        if (v == null) {
            return ExcelDocumentParser.DEFAULT_HEADER_ROWS;
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(v.toString());
        } catch (NumberFormatException e) {
            return ExcelDocumentParser.DEFAULT_HEADER_ROWS;
        }
    }
}
