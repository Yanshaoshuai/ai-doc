package com.example.resumerag.rag;

import java.util.ArrayList;
import java.util.List;

public final class MarkdownChunker {

    private MarkdownChunker() {
    }

    /**
     * 将 Markdown 正文切成多段文本，供向量化与检索使用。
     * <p>
     * 策略概要：
     * <ul>
     *   <li>先按「空行」（连续换行）拆成段落，尽量保持语义边界；</li>
     *   <li>再顺序合并段落，使每段字符数不超过 {@code maxChars}（合并时在段间插入 {@code \n\n}）；</li>
     *   <li>若合并前已会超长，则先落盘当前累积段，再追加新段落；单段本身超过上限时，追加后立即落盘。</li>
     * </ul>
     *
     * @param markdown 原始 Markdown，可为 null
     * @param maxChars 单段最大字符数（含段间分隔符），须为正数；调用方应保证与嵌入模型上下文一致
     * @return 非 null 的片段列表；无有效内容时为空列表
     */
    public static List<String> chunk(String markdown, int maxChars) {
        if (markdown == null || markdown.isBlank()) {
            return List.of();
        }
        // 统一换行，去掉首尾空白，避免 \r\n 与不可见空白影响分段
        String normalized = markdown.replace("\r\n", "\n").trim();
        // Markdown 惯例：空行分隔块级内容，比固定字符窗口更符合「一段一意」
        String[] paragraphs = normalized.split("\n{2,}");
        List<String> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String p : paragraphs) {
            String block = p.strip();
            if (block.isEmpty()) {
                continue;
            }
            // 再拼上一段会超过 maxChars：先输出已有累积，避免单段无限增长
            if (current.length() + block.length() + 2 > maxChars && current.length() > 0) {
                chunks.add(current.toString().strip());
                current = new StringBuilder();
            }
            if (current.length() > 0) {
                current.append("\n\n");
            }
            current.append(block);
            // 单段或合并后已达上限：立即输出，下一段从新 buffer 开始
            if (current.length() >= maxChars) {
                chunks.add(current.toString().strip());
                current = new StringBuilder();
            }
        }
        if (current.length() > 0) {
            chunks.add(current.toString().strip());
        }
        // 极端情况：拆段后每段 strip 都为空，但 normalized 非空（极少见），退回整篇以免丢数据
        if (chunks.isEmpty()) {
            chunks.add(normalized);
        }
        return chunks;
    }
}
