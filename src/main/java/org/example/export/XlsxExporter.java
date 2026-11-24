package org.example.export;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.commonmark.ext.gfm.tables.TableBlock;
import org.commonmark.ext.gfm.tables.TableHead;
import org.commonmark.node.Heading;
import org.commonmark.node.ListBlock;
import org.commonmark.node.Node;
import org.commonmark.node.OrderedList;
import org.commonmark.node.ThematicBreak;
import org.springframework.stereotype.Component;

@Component
public class XlsxExporter {
    private static final int TEXT_COLUMN_WIDTH = 90 * 256;

    private final MarkdownRenderer markdownRenderer;

    public XlsxExporter(MarkdownRenderer markdownRenderer) {
        this.markdownRenderer = markdownRenderer;
    }

    // 标题、段落、列表逐行写入 A 列，Markdown 表格展开到多列
    public byte[] export(String title, String markdown) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(safeSheetName(title));
            Styles styles = new Styles(workbook);
            int rowIndex = 0;
            int maxColumns = 1;
            Node root = markdownRenderer.parse(markdown);
            for (Node block = root.getFirstChild(); block != null; block = block.getNext()) {
                if (block instanceof ThematicBreak) {
                    rowIndex++;
                } else if (block instanceof Heading) {
                    write(sheet.createRow(rowIndex++), 0, MarkdownRenderer.plainText(block), styles.heading);
                } else if (block instanceof ListBlock list) {
                    rowIndex = writeList(sheet, list, rowIndex, 0, styles.text);
                } else if (block instanceof TableBlock table) {
                    for (Node section = table.getFirstChild(); section != null; section = section.getNext()) {
                        CellStyle style = section instanceof TableHead ? styles.tableHead : styles.tableCell;
                        for (Node tableRow = section.getFirstChild(); tableRow != null; tableRow = tableRow.getNext()) {
                            Row row = sheet.createRow(rowIndex++);
                            int column = 0;
                            for (Node cell = tableRow.getFirstChild(); cell != null; cell = cell.getNext()) {
                                write(row, column++, MarkdownRenderer.plainText(cell), style);
                            }
                            maxColumns = Math.max(maxColumns, column);
                        }
                    }
                    rowIndex++;
                } else {
                    write(sheet.createRow(rowIndex++), 0, MarkdownRenderer.plainText(block), styles.text);
                }
            }
            sheet.setColumnWidth(0, TEXT_COLUMN_WIDTH);
            for (int column = 1; column < maxColumns; column++) sheet.setColumnWidth(column, 24 * 256);
            workbook.write(output);
            return output.toByteArray();
        }
    }

    // 列表项逐行写入，嵌套列表另起一行并缩进
    private int writeList(Sheet sheet, ListBlock list, int rowIndex, int depth, CellStyle style) {
        int index = list instanceof OrderedList ordered && ordered.getMarkerStartNumber() != null
                ? ordered.getMarkerStartNumber() : 1;
        for (Node item = list.getFirstChild(); item != null; item = item.getNext(), index++) {
            String marker = "    ".repeat(depth) + (list instanceof OrderedList ? index + ". " : "• ");
            boolean first = true;
            for (Node child = item.getFirstChild(); child != null; child = child.getNext()) {
                if (child instanceof ListBlock nested) {
                    rowIndex = writeList(sheet, nested, rowIndex, depth + 1, style);
                } else {
                    String text = MarkdownRenderer.plainText(child);
                    write(sheet.createRow(rowIndex++), 0, (first ? marker : "    ".repeat(depth + 1)) + text, style);
                    first = false;
                }
            }
        }
        return rowIndex;
    }

    private void write(Row row, int column, String value, CellStyle style) {
        var cell = row.createCell(column);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private String safeSheetName(String title) {
        String name = title.replaceAll("[\\\\/?*\\[\\]:]", " ").trim();
        if (name.isEmpty()) name = "内容";
        return name.length() > 31 ? name.substring(0, 31) : name;
    }

    private static final class Styles {
        final CellStyle heading;
        final CellStyle text;
        final CellStyle tableHead;
        final CellStyle tableCell;

        Styles(XSSFWorkbook workbook) {
            Font bold = workbook.createFont();
            bold.setBold(true);
            bold.setFontHeightInPoints((short) 13);
            heading = workbook.createCellStyle();
            heading.setFont(bold);

            text = workbook.createCellStyle();
            text.setWrapText(true);

            Font headFont = workbook.createFont();
            headFont.setBold(true);
            tableHead = bordered(workbook);
            tableHead.setFont(headFont);
            tableHead.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            tableHead.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            tableCell = bordered(workbook);
        }

        private static CellStyle bordered(XSSFWorkbook workbook) {
            CellStyle style = workbook.createCellStyle();
            style.setWrapText(true);
            style.setBorderTop(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            style.setBorderBottom(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            style.setBorderLeft(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            style.setBorderRight(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            return style;
        }
    }
}
