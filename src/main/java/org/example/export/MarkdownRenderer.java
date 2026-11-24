package org.example.export;

import java.util.List;
import org.commonmark.Extension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.Code;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Node;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

@Component
public class MarkdownRenderer {
    private static final String STYLE = """
            body{font-family:'CJK','PingFang SC','Microsoft YaHei',sans-serif;color:#1f2937;line-height:1.75;font-size:14px;margin:32px}
            h1{font-size:24px;border-bottom:2px solid #2463d4;padding-bottom:8px}h2{font-size:19px;margin-top:24px}h3{font-size:16px}
            table{border-collapse:collapse;width:100%;margin:12px 0}th,td{border:1px solid #cbd5e1;padding:6px 10px;text-align:left}
            th{background:#eef3fb}code{background:#f1f5f9;padding:1px 4px}blockquote{border-left:4px solid #cbd5e1;margin:0;padding-left:12px;color:#475569}
            hr{border:0;border-top:1px solid #e2e8f0}
            """;

    private final List<Extension> extensions = List.of(TablesExtension.create());
    private final Parser parser = Parser.builder().extensions(extensions).build();
    private final HtmlRenderer renderer = HtmlRenderer.builder().extensions(extensions).escapeHtml(true).build();

    public Node parse(String markdown) {
        return parser.parse(markdown);
    }

    public String toHtmlDocument(String title, String markdown) {
        return """
                <!DOCTYPE html>
                <html lang="zh-CN"><head><meta charset="UTF-8"/><title>%s</title><style>%s</style></head>
                <body>%s</body></html>
                """.formatted(HtmlUtils.htmlEscape(title), STYLE, renderer.render(parse(markdown)));
    }

    // 提取节点内的纯文本，供 Word / Excel 导出使用
    public static String plainText(Node node) {
        StringBuilder text = new StringBuilder();
        appendText(node, text);
        return text.toString().trim();
    }

    private static void appendText(Node node, StringBuilder text) {
        if (node instanceof Text value) text.append(value.getLiteral());
        else if (node instanceof Code code) text.append(code.getLiteral());
        else if (node instanceof SoftLineBreak || node instanceof HardLineBreak) text.append('\n');
        for (Node child = node.getFirstChild(); child != null; child = child.getNext()) {
            appendText(child, text);
        }
    }
}
