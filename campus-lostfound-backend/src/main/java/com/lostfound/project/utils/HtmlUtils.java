package com.lostfound.project.utils;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;

/**
 * 富文本安全工具：公告/指南等富文本统一经 Jsoup 白名单清洗后落库（防 XSS），
 * 列表摘要用纯文本提取；前端渲染前仍会过 DOMPurify 形成双保险
 */
public final class HtmlUtils {

    /**
     * 白名单说明：relaxed 覆盖 wangEditor 常规输出（标题/列表/表格/图片/链接/引用/代码），
     * 追加删除线 s/del 与行内 style（字号、颜色、对齐），图片仅允许 http(s) 与站内相对路径
     */
    private static final Safelist RICH_TEXT = Safelist.relaxed()
            .addTags("s", "del", "ins", "figure", "figcaption")
            .addAttributes(":all", "style")
            .addProtocols("img", "src", "http", "https")
            .addProtocols("a", "href", "http", "https")
            .preserveRelativeLinks(true);

    private static final Document.OutputSettings OUTPUT = new Document.OutputSettings().prettyPrint(false);

    /** baseUri 仅用于相对链接协议校验，preserveRelativeLinks 保证站内 /uploads 图片不被改写为绝对地址 */
    private static final String BASE_URI = "http://localhost";

    private static final int SUMMARY_MAX = 100;

    private HtmlUtils() {
    }

    /**
     * 富文本清洗：剥离 script/iframe/事件属性与 javascript: 协议，保留常规排版标签
     */
    public static String sanitize(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        String cleaned = Jsoup.clean(html, BASE_URI, RICH_TEXT, OUTPUT);
        // style 属性值为原文保留，额外兜底剔除注入的脚本协议字样
        return cleaned.replaceAll("(?i)javascript\\s*:", "").trim();
    }

    /**
     * 富文本转纯文本摘要（默认截断 100 字，超出补省略号）
     */
    public static String summary(String html) {
        return summary(html, SUMMARY_MAX);
    }

    /**
     * 富文本转纯文本并截断指定长度
     */
    public static String summary(String html, int max) {
        String text = plainText(html);
        if (text.length() <= max) {
            return text;
        }
        return text.substring(0, max) + "…";
    }

    /**
     * 富文本转纯文本（压缩空白，供通知内容与敏感词检查使用）
     */
    public static String plainText(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        return Jsoup.parse(html).wholeText().replaceAll("\\s+", " ").trim();
    }
}
