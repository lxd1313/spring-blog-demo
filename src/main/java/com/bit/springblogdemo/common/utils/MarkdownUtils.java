package com.bit.springblogdemo.common.utils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Markdown 纯文本摘要提取与字数统计工具
 */
public final class MarkdownUtils {

    private static final int AUTO_SUMMARY_MAX_LEN = 180;
    private static final int CUSTOM_SUMMARY_MAX_LEN = 260;

    private static final Pattern FENCED_CODE = Pattern.compile("```[\\s\\S]*?```");
    private static final Pattern INLINE_CODE = Pattern.compile("`([^`]+)`");
    private static final Pattern IMAGE = Pattern.compile("!\\[([^\\]]*)\\]\\([^)]+\\)");
    private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)\\]\\([^)]+\\)");
    private static final Pattern HEADING = Pattern.compile("(?m)^#{1,6}\\s+");
    private static final Pattern QUOTE = Pattern.compile("(?m)^\\s*>\\s?");
    private static final Pattern UNORDERED_LIST = Pattern.compile("(?m)^\\s*[-*+]\\s+(\\[[ xX]\\]\\s+)?");
    private static final Pattern ORDERED_LIST = Pattern.compile("(?m)^\\s*\\d+\\.\\s+");
    private static final Pattern EMPHASIS = Pattern.compile("[*_~]+");
    private static final Pattern MULTI_SPACE = Pattern.compile("\\s+");
    private static final Pattern CJK_CHAR = Pattern.compile("[\\u4e00-\\u9fa5]");
    private static final Pattern WORD_TOKEN = Pattern.compile("[A-Za-z0-9_]+");

    private MarkdownUtils() {
    }

    /**
     * 去除 Markdown 语法符号，得到干净的纯文本
     */
    public static String stripMarkdown(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return "";
        }
        String text = FENCED_CODE.matcher(markdown).replaceAll(" ");
        text = INLINE_CODE.matcher(text).replaceAll("$1");
        text = IMAGE.matcher(text).replaceAll("$1");
        text = LINK.matcher(text).replaceAll("$1");
        text = HEADING.matcher(text).replaceAll("");
        text = QUOTE.matcher(text).replaceAll("");
        text = UNORDERED_LIST.matcher(text).replaceAll("");
        text = ORDERED_LIST.matcher(text).replaceAll("");
        text = EMPHASIS.matcher(text).replaceAll("");
        text = text.replace('|', ' ');
        text = MULTI_SPACE.matcher(text).replaceAll(" ").trim();
        return text;
    }

    /**
     * 生成最终存库摘要：优先使用作者手填摘要，留空时自动从正文提炼
     */
    public static String buildSummary(String customSummary, String markdown) {
        if (customSummary != null && !customSummary.isBlank()) {
            String trimmed = MULTI_SPACE.matcher(customSummary.trim()).replaceAll(" ");
            return truncate(trimmed, CUSTOM_SUMMARY_MAX_LEN);
        }
        String plain = stripMarkdown(markdown);
        if (plain.isEmpty()) {
            return "";
        }
        return truncate(plain, AUTO_SUMMARY_MAX_LEN);
    }

    /**
     * 统计中文字数与英文单词数（与前端 MdEngine.getStats 口径一致）
     */
    public static int countWords(String markdown) {
        String plain = stripMarkdown(markdown);
        if (plain.isEmpty()) {
            return 0;
        }
        int cjkCount = 0;
        Matcher cjkMatcher = CJK_CHAR.matcher(plain);
        while (cjkMatcher.find()) {
            cjkCount++;
        }
        String withoutCjk = CJK_CHAR.matcher(plain).replaceAll(" ");
        int wordCount = 0;
        Matcher wordMatcher = WORD_TOKEN.matcher(withoutCjk);
        while (wordMatcher.find()) {
            wordCount++;
        }
        return cjkCount + wordCount;
    }

    private static String truncate(String text, int maxLen) {
        if (text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen - 1).trim() + "…";
    }
}
