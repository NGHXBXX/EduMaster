package org.example.generation;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class GenerationService {
    static final String ANSWER_HEADING = "## 参考答案与解析";
    // 匹配任意级别的“参考答案”标题，作为题目与答案的分界
    private static final Pattern ANSWER_SECTION = Pattern.compile("(?m)^#{1,6}\\s*(参考)?答案.*$");

    private final DeepSeekChatClient deepSeekChatClient;

    public GenerationService(DeepSeekChatClient deepSeekChatClient) {
        this.deepSeekChatClient = deepSeekChatClient;
    }

    public GeneratedMaterial generate(GenerationRequest request) {
        String contentType = switch (request.type()) {
            case "exam" -> "一份试卷";
            case "questions" -> "一组随堂题";
            default -> "一份完整的教学设计（含课堂练习题）";
        };
        String prompt = """
                请基于以下教学意向生成%s。
                学科：%s
                教材版本：%s
                年级：%s
                知识点/课题：%s
                教学目标：%s
                要求：内容适合中国基础教育课堂，结构清晰，可直接修改使用。
                题目部分只写题目，不要在题目下方写答案。
                全部题目写完后，单独输出一个标题“%s”，按题号逐题给出：答案、解析；试卷还需给出每题分值与评分标准。
                每一道题都必须有答案，不能遗漏，不能写“略”。
                输出格式：使用 Markdown（标题、列表、表格），数学式用普通文本书写，不要使用 LaTeX。
                需要配图时（如函数图像、几何图形、实验装置、示意图），在对应位置输出一个 svg 代码块（三个反引号 + svg），
                用规范的 SVG 画出简图：viewBox 用 0 0 640 400，只用 line/circle/rect/path/polygon/polyline/text 等基础元素，
                文字用 text 元素并设置 fill，不要引用外部图片或字体。代码块前用一句话说明这是什么图。
                """.formatted(contentType, request.subject(), request.textbook(), request.grade(),
                request.topic(), request.objective() == null ? "理解概念并能够应用" : request.objective(),
                ANSWER_HEADING.substring(3));
        String content = deepSeekChatClient.complete(prompt);

        Matcher matcher = ANSWER_SECTION.matcher(content);
        if (matcher.find()) {
            return new GeneratedMaterial(content.substring(0, matcher.start()).replaceAll("(\\s*-{3,}\\s*)+$", "").strip(),
                    content.substring(matcher.start()).strip());
        }
        // 模型漏写答案时，针对已生成的题目补一次答案
        return new GeneratedMaterial(content.strip(), supplementAnswers(content));
    }

    private String supplementAnswers(String questions) {
        String answers = deepSeekChatClient.complete("""
                下面是一份教学材料中的题目。请按题号逐题给出答案和解析，每题都必须有答案。
                以标题“%s”开头，使用 Markdown 输出，数学式用普通文本书写，不要使用 LaTeX。

                %s
                """.formatted(ANSWER_HEADING, questions)).strip();
        return ANSWER_SECTION.matcher(answers).lookingAt() ? answers : ANSWER_HEADING + "\n\n" + answers;
    }

    public record GeneratedMaterial(String questions, String answers) {
        public String fullContent() {
            return questions + "\n\n" + answers;
        }
    }
}
