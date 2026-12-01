package org.example.saved;

/**
 * 已保存的教学材料（题目与答案分离存储）。
 */
public record SavedMaterial(
        String id,
        String title,
        String subject,
        String grade,
        String type,
        String questions,
        String answers,
        long createdAt
) {
    public String content() {
        String q = questions == null ? "" : questions.trim();
        String a = answers == null ? "" : answers.trim();
        return a.isEmpty() ? q : q + "\n\n" + a;
    }
}
