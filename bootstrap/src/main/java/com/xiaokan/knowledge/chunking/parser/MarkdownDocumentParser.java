package com.xiaokan.knowledge.chunking.parser;

import com.xiaokan.knowledge.chunking.parser.model.AssetRef;
import com.xiaokan.knowledge.chunking.parser.model.Block;
import com.xiaokan.knowledge.chunking.parser.model.CodeBlock;
import com.xiaokan.knowledge.chunking.parser.model.HeadingBlock;
import com.xiaokan.knowledge.chunking.parser.model.HtmlTableBlock;
import com.xiaokan.knowledge.chunking.parser.model.ImageBlock;
import com.xiaokan.knowledge.chunking.parser.model.ListBlock;
import com.xiaokan.knowledge.chunking.parser.model.ParagraphBlock;
import com.xiaokan.knowledge.chunking.parser.model.ParsedDocument;
import com.xiaokan.knowledge.chunking.parser.model.Provenance;
import com.xiaokan.knowledge.enums.FileType;
import org.commonmark.ext.gfm.tables.TableBlock;
import org.commonmark.ext.gfm.tables.TableBody;
import org.commonmark.ext.gfm.tables.TableCell;
import org.commonmark.ext.gfm.tables.TableHead;
import org.commonmark.ext.gfm.tables.TableRow;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.BulletList;
import org.commonmark.node.Code;
import org.commonmark.node.Document;
import org.commonmark.node.Emphasis;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Heading;
import org.commonmark.node.HtmlBlock;
import org.commonmark.node.Image;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Link;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.OrderedList;
import org.commonmark.node.Paragraph;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.StrongEmphasis;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Markdown 文档解析器：用 commonmark-java 解析 AST，按标题、段落、代码块、列表、GFM 表格与内嵌 HTML 产出对应 Block
 * <p>
 * 同时认领 txt：纯文本的缩进段落与列表交给本解析器至少能拿到结构
 */
@Component
public class MarkdownDocumentParser implements DocumentParser {

    /**
     * commonmark 解析器，线程安全可共享
     */
    private static final Parser PARSER = Parser.builder()
            .extensions(List.of(TablesExtension.create()))
            .build();

    @Override
    public ParserType getParserType() {
        return ParserType.MARKDOWN;
    }

    @Override
    public Set<FileType> supportedFileTypes() {
        return Set.of(FileType.MARKDOWN, FileType.TXT);
    }

    @Override
    public ParsedDocument parseStructured(byte[] content, Map<String, Object> options) {
        if (content == null || content.length == 0) {
            return ParsedDocument.of(List.of());
        }

        String text = new String(content, StandardCharsets.UTF_8);
        Provenance prov = Provenance.ofFile(extractSourceFile(options));

        Document doc = (Document) PARSER.parse(text);
        BlockExtractingVisitor visitor = new BlockExtractingVisitor(prov);
        doc.accept(visitor);

        return ParsedDocument.of(visitor.getBlocks(), Map.of(
                "parser", getParserType().getType(),
                "blocks", visitor.getBlocks().size()
        ));
    }

    private static String extractSourceFile(Map<String, Object> options) {
        if (options == null) {
            return "";
        }
        Object v = options.get("sourceFile");
        return v == null ? "" : v.toString();
    }

    // ===================== AST Visitor =====================

    /**
     * AST 访问器：commonmark 节点 → Block，只处理顶层 block，不递归进嵌套
     * （列表项内的代码块仍归 ListBlock）
     */
    private static final class BlockExtractingVisitor extends AbstractVisitor {

        private final Provenance provenance;
        private final List<Block> blocks = new ArrayList<>();

        BlockExtractingVisitor(Provenance provenance) {
            this.provenance = provenance;
        }

        List<Block> getBlocks() {
            return blocks;
        }

        @Override
        public void visit(Heading heading) {
            blocks.add(new HeadingBlock(
                    provenance,
                    heading.getLevel(),
                    extractInlineText(heading)
            ));
            // 不向下递归，标题内的 inline 已合并
        }

        @Override
        public void visit(Paragraph paragraph) {
            // 只处理顶层段落，列表项内的段落归 ListBlock
            if (paragraph.getParent() instanceof ListItem) {
                return;
            }
            // 独占一行的图片按图片块产出，而不是压成一段只剩 alt 文本的文字
            Image standaloneImage = asStandaloneImage(paragraph);
            if (standaloneImage != null) {
                blocks.add(toImageBlock(standaloneImage, provenance));
                return;
            }
            String text = extractInlineText(paragraph);
            if (!text.isEmpty()) {
                blocks.add(new ParagraphBlock(provenance, text));
            }
        }

        /**
         * 内嵌 HTML：{@code HtmlBlock} 是叶子节点、内容只在 literal 里，不接管就被基类的 visitChildren 静默丢弃
         * <p>
         * 表格另立块类型，落成段落会被按字符硬切、断面停在标签中间
         */
        @Override
        public void visit(HtmlBlock htmlBlock) {
            String html = htmlBlock.getLiteral() == null ? "" : htmlBlock.getLiteral().strip();
            if (html.isEmpty()) {
                return;
            }
            blocks.add(html.regionMatches(true, 0, "<table", 0, 6)
                    ? new HtmlTableBlock(provenance, html)
                    : new ParagraphBlock(provenance, html));
        }

        @Override
        public void visit(FencedCodeBlock codeBlock) {
            blocks.add(new CodeBlock(
                    provenance,
                    codeBlock.getInfo(),
                    stripTrailingNewline(codeBlock.getLiteral())
            ));
        }

        @Override
        public void visit(IndentedCodeBlock codeBlock) {
            blocks.add(new CodeBlock(
                    provenance,
                    null,
                    stripTrailingNewline(codeBlock.getLiteral())
            ));
        }

        @Override
        public void visit(BulletList bulletList) {
            blocks.add(buildListBlock(bulletList, false));
            // 不向下递归
        }

        @Override
        public void visit(OrderedList orderedList) {
            blocks.add(buildListBlock(orderedList, true));
            // 不向下递归
        }

        @Override
        public void visit(org.commonmark.node.CustomBlock customBlock) {
            // GFM TableBlock 是 CustomBlock 子类
            if (customBlock instanceof TableBlock tableBlock) {
                handleTable(tableBlock);
                return;
            }
            super.visit(customBlock);
        }

        private ListBlock buildListBlock(Node listNode, boolean ordered) {
            List<String> items = new ArrayList<>();
            Node child = listNode.getFirstChild();
            while (child != null) {
                if (child instanceof ListItem item) {
                    // 顶层标记由 ListChunker 从 1 起编号补上，项内续行按同一标记宽度缩进
                    items.add(extractListItemText(item, listMarker(ordered, items.size() + 1).length()));
                }
                child = child.getNext();
            }
            return new ListBlock(provenance, ordered, items);
        }

        private void handleTable(TableBlock tableBlock) {
            List<String> headers = new ArrayList<>();
            List<List<String>> rows = new ArrayList<>();

            Node child = tableBlock.getFirstChild();
            while (child != null) {
                if (child instanceof TableHead head) {
                    Node hr = head.getFirstChild();
                    if (hr instanceof TableRow tr) {
                        headers.addAll(extractCellTexts(tr));
                    }
                } else if (child instanceof TableBody body) {
                    Node tr = body.getFirstChild();
                    while (tr != null) {
                        if (tr instanceof TableRow row) {
                            rows.add(extractCellTexts(row));
                        }
                        tr = tr.getNext();
                    }
                }
                child = child.getNext();
            }

            blocks.add(new com.xiaokan.knowledge.chunking.parser.model.TableBlock(
                    provenance,
                    headers,
                    rows
            ));
        }

        private List<String> extractCellTexts(TableRow row) {
            List<String> cells = new ArrayList<>();
            Node cell = row.getFirstChild();
            while (cell != null) {
                if (cell instanceof TableCell tc) {
                    cells.add(extractInlineText(tc).trim());
                }
                cell = cell.getNext();
            }
            return cells;
        }
    }

    /**
     * 拼接节点内所有 inline 文本（Text / Code / Link / Emphasis 等），
     * Link 保留 {@code [text](url)} 形式以与下游 ImageChunker 风格一致
     */
    private static String extractInlineText(Node parent) {
        StringBuilder sb = new StringBuilder();
        Node child = parent.getFirstChild();
        while (child != null) {
            appendInline(sb, child);
            child = child.getNext();
        }
        return sb.toString();
    }

    /**
     * 列表项文本：首段沿用行内拼接，其后的段落与子列表各起一行
     * <p>
     * 子列表不并到首行：父项没有正文时首行留空，子项才不会顶上父项的编号；
     * 两个子列表之间空一行保住分组边界；{@code indent} 是父项留给本项的缩进
     */
    private static String extractListItemText(ListItem item, int indent) {
        StringBuilder sb = new StringBuilder();
        boolean previousWasList = false;
        Node child = item.getFirstChild();
        while (child != null) {
            boolean nestedList = child instanceof BulletList || child instanceof OrderedList;
            String text = nestedList ? extractNestedListText(child) : extractInlineText(child).trim();
            if (!text.isEmpty()) {
                if (sb.isEmpty() && !nestedList) {
                    sb.append(text);
                } else {
                    if (nestedList && previousWasList) {
                        sb.append('\n');
                    }
                    sb.append('\n').append(indentLines(text, indent));
                }
                previousWasList = nestedList;
            }
            child = child.getNext();
        }
        return sb.toString();
    }

    /**
     * 子列表文本：逐项带上自己的标记，首行之外的行挪到标记宽度下，有序列表沿用原文起始编号
     */
    private static String extractNestedListText(Node listNode) {
        boolean ordered = listNode instanceof OrderedList;
        int number = ordered ? ((OrderedList) listNode).getMarkerStartNumber() : 1;
        StringBuilder sb = new StringBuilder();
        Node child = listNode.getFirstChild();
        while (child != null) {
            if (child instanceof ListItem item) {
                String marker = listMarker(ordered, number++);
                if (!sb.isEmpty()) {
                    sb.append('\n');
                }
                sb.append(marker).append(shiftLines(extractListItemText(item, 0), marker.length()));
            }
            child = child.getNext();
        }
        return sb.toString();
    }

    private static String listMarker(boolean ordered, int number) {
        return ordered ? number + ". " : "- ";
    }

    private static String indentLines(String text, int indent) {
        String pad = " ".repeat(indent);
        return pad + text.replace("\n", "\n" + pad);
    }

    /**
     * 首行不动，其余各行补 {@code indent} 格
     */
    private static String shiftLines(String text, int indent) {
        return text.replace("\n", "\n" + " ".repeat(indent));
    }

    private static void appendInline(StringBuilder sb, Node node) {
        if (node instanceof Text t) {
            sb.append(t.getLiteral());
        } else if (node instanceof Code code) {
            sb.append('`').append(code.getLiteral()).append('`');
        } else if (node instanceof Link link) {
            String inner = extractInlineText(link);
            String dest = link.getDestination();
            sb.append('[').append(inner).append("](").append(dest).append(')');
        } else if (node instanceof Image image) {
            // 必须带上 URL：只剩 alt 文本的话，md 里的图在知识库中既不可引用也不可预览
            sb.append("![").append(extractInlineText(image)).append("](")
                    .append(image.getDestination() == null ? "" : image.getDestination()).append(')');
        } else if (node instanceof Emphasis || node instanceof StrongEmphasis) {
            // 保留 inline 文本，丢掉 markdown 强调标记
            sb.append(extractInlineText(node));
        } else if (node instanceof SoftLineBreak || node instanceof HardLineBreak) {
            sb.append('\n');
        } else if (node.getFirstChild() != null) {
            Node child = node.getFirstChild();
            while (child != null) {
                appendInline(sb, child);
                child = child.getNext();
            }
        }
    }

    /**
     * 段落是否只包含一张图片（允许周围有空白文本）
     */
    private static Image asStandaloneImage(Paragraph paragraph) {
        Image found = null;
        Node child = paragraph.getFirstChild();
        while (child != null) {
            if (child instanceof Image image) {
                if (found != null) {
                    return null;
                }
                found = image;
            } else if (!(child instanceof SoftLineBreak || child instanceof HardLineBreak)
                    && !(child instanceof Text text && text.getLiteral().isBlank())) {
                return null;
            }
            child = child.getNext();
        }
        return found;
    }

    /**
     * 图片节点 → 图片块：地址是作者写的原样地址（外链或相对路径），不经资产上传
     */
    private static ImageBlock toImageBlock(Image image, Provenance provenance) {
        String url = image.getDestination() == null ? "" : image.getDestination();
        String altText = extractInlineText(image);
        return new ImageBlock(
                provenance,
                new AssetRef(url, guessImageMime(url)),
                image.getTitle(),
                altText
        );
    }

    /**
     * 按地址后缀猜 MIME：图片地址不经过字节探测，只能按扩展名给一个合理值
     */
    private static String guessImageMime(String url) {
        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png")) {
            return "image/png";
        }
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (lower.endsWith(".gif")) {
            return "image/gif";
        }
        if (lower.endsWith(".webp")) {
            return "image/webp";
        }
        if (lower.endsWith(".svg")) {
            return "image/svg+xml";
        }
        return null;
    }

    private static String stripTrailingNewline(String s) {
        if (s == null) {
            return "";
        }
        if (s.endsWith("\n")) {
            return s.substring(0, s.length() - 1);
        }
        return s;
    }
}
