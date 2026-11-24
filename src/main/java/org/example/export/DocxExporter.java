package org.example.export;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.commonmark.ext.gfm.tables.TableBlock;
import org.commonmark.ext.gfm.tables.TableCell;
import org.commonmark.ext.gfm.tables.TableHead;
import org.commonmark.ext.gfm.tables.TableRow;
import org.commonmark.node.BlockQuote;
import org.commonmark.node.BulletList;
import org.commonmark.node.Code;
import org.commonmark.node.Emphasis;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Heading;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.ListBlock;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.OrderedList;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.StrongEmphasis;
import org.commonmark.node.Text;
import org.commonmark.node.ThematicBreak;
import org.springframework.stereotype.Component;

@Component
public class DocxExporter {
    private static final String FONT = "宋体";
    private static final int[] HEADING_SIZES = {20, 16, 14, 13, 12, 12};

    private final MarkdownRenderer markdownRenderer;

    public DocxExporter(MarkdownRenderer markdownRenderer) {
        this.markdownRenderer = markdownRenderer;
    }

    public byte[] export(String markdown) throws IOException {
        try (XWPFDocument document = new XWPFDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Node root = markdownRenderer.parse(markdown);
            for (Node block = root.getFirstChild(); block != null; block = block.getNext()) {
                writeBlock(document, block, 0);
            }
            document.write(output);
            return output.toByteArray();
        }
    }

    private void writeBlock(XWPFDocument document, Node block, int depth) {
        if (block instanceof Heading heading) {
            XWPFParagraph paragraph = document.createParagraph();
            writeInline(paragraph, heading, true, HEADING_SIZES[Math.min(heading.getLevel(), 6) - 1]);
        } else if (block instanceof ListBlock list) {
            int index = list instanceof OrderedList ordered && ordered.getMarkerStartNumber() != null
                    ? ordered.getMarkerStartNumber() : 1;
            for (Node item = list.getFirstChild(); item != null; item = item.getNext(), index++) {
                writeListItem(document, (ListItem) item, list instanceof BulletList ? "• " : index + ". ", depth);
            }
        } else if (block instanceof TableBlock table) {
            writeTable(document, table);
        } else if (block instanceof FencedCodeBlock code) {
            writeText(document, code.getLiteral().stripTrailing(), depth);
        } else if (block instanceof IndentedCodeBlock code) {
            writeText(document, code.getLiteral().stripTrailing(), depth);
        } else if (block instanceof ThematicBreak) {
            document.createParagraph();
        } else if (block instanceof BlockQuote quote) {
            for (Node child = quote.getFirstChild(); child != null; child = child.getNext()) {
                writeBlock(document, child, depth + 1);
            }
        } else {
            XWPFParagraph paragraph = document.createParagraph();
            paragraph.setIndentationLeft(depth * 420);
            writeInline(paragraph, block, false, 11);
        }
    }

    private void writeListItem(XWPFDocument document, ListItem item, String marker, int depth) {
        boolean first = true;
        for (Node child = item.getFirstChild(); child != null; child = child.getNext()) {
            if (child instanceof ListBlock) {
                writeBlock(document, child, depth + 1);
            } else if (first) {
                XWPFParagraph paragraph = document.createParagraph();
                paragraph.setIndentationLeft((depth + 1) * 420);
                paragraph.setIndentationHanging(280);
                run(paragraph, marker, false, 11);
                writeInline(paragraph, child, false, 11);
                first = false;
            } else {
                writeBlock(document, child, depth + 1);
            }
        }
    }

    private void writeTable(XWPFDocument document, TableBlock table) {
        XWPFTable docTable = document.createTable();
        docTable.setWidth("100%");
        boolean firstRow = true;
        for (Node section = table.getFirstChild(); section != null; section = section.getNext()) {
            boolean header = section instanceof TableHead;
            for (Node row = section.getFirstChild(); row != null; row = row.getNext()) {
                XWPFTableRow docRow = firstRow ? docTable.getRow(0) : docTable.createRow();
                int column = 0;
                for (Node cell = row.getFirstChild(); cell != null; cell = cell.getNext(), column++) {
                    if (!(row instanceof TableRow) || !(cell instanceof TableCell)) continue;
                    if (docRow.getCell(column) == null) docRow.addNewTableCell();
                    XWPFParagraph paragraph = docRow.getCell(column).getParagraphs().get(0);
                    writeInline(paragraph, cell, header, 10);
                }
                firstRow = false;
            }
        }
        document.createParagraph();
    }

    private void writeText(XWPFDocument document, String text, int depth) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setIndentationLeft(depth * 420);
        run(paragraph, text, false, 10);
    }

    private void writeInline(XWPFParagraph paragraph, Node parent, boolean bold, int size) {
        for (Node node = parent.getFirstChild(); node != null; node = node.getNext()) {
            if (node instanceof Text text) run(paragraph, text.getLiteral(), bold, size);
            else if (node instanceof Code code) run(paragraph, code.getLiteral(), bold, size);
            else if (node instanceof StrongEmphasis) writeInline(paragraph, node, true, size);
            else if (node instanceof Emphasis) writeInline(paragraph, node, bold, size);
            else if (node instanceof SoftLineBreak) run(paragraph, " ", bold, size);
            else if (node instanceof HardLineBreak) paragraph.createRun().addBreak();
            else writeInline(paragraph, node, bold, size);
        }
    }

    private void run(XWPFParagraph paragraph, String text, boolean bold, int size) {
        String[] lines = text.split("\n", -1);
        XWPFRun run = paragraph.createRun();
        run.setFontFamily(FONT);
        run.setFontSize(size);
        run.setBold(bold);
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) run.addBreak();
            run.setText(lines[i], i);
        }
    }
}
