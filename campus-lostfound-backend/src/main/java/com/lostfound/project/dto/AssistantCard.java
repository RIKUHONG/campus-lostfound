package com.lostfound.project.dto;

import com.lostfound.project.utils.JsonUtils;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 寻物助手结构化卡片 DTO（链路 C SSE card 事件 / 历史消息 cards 字段共用）
 * 落库形态：以 LF_CARDS 注释块追加在 assistant content 末尾，历史接口解析剥离后回放
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AssistantCard {

    public static final String TYPE_FOUND = "found";
    public static final String TYPE_LOST = "lost";
    public static final String TYPE_GUIDE = "guide";

    /** LF_CARDS 注释块标记：<!--LF_CARDS:[...]-->（贪婪匹配到结尾的 ]-->，卡片摘要含 ] 时不截断） */
    private static final String MARKER_PREFIX = "<!--LF_CARDS:";
    private static final String MARKER_SUFFIX = "-->";
    private static final Pattern MARKER_PATTERN =
            Pattern.compile(MARKER_PREFIX + "(\\[.*\\])" + MARKER_SUFFIX, Pattern.DOTALL);

    /** 卡片类型（found-招领 / lost-寻物 / guide-办事指南） */
    private String type;

    private Item item;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {

        private Long id;

        /** 与 system prompt 注入编号一致，回答引用编号可对应到卡片 */
        private Integer no;

        /** 标题（guide 为问题） */
        private String title;

        /** 分类全路径（guide 为分类中文标签） */
        private String categoryName;

        /** 地点全路径 */
        private String locationName;

        /** 拾获/丢失时间（yyyy-MM-dd HH:mm，guide 为 null） */
        private String time;

        private Integer status;

        private String statusLabel;

        /** found 专用：user-用户发布 / staff-招领处代管 */
        private String source;

        /** 描述/答案摘要 */
        private String summary;
    }

    public static AssistantCard found(Item item) {
        return new AssistantCard(TYPE_FOUND, item);
    }

    public static AssistantCard lost(Item item) {
        return new AssistantCard(TYPE_LOST, item);
    }

    public static AssistantCard guide(Item item) {
        return new AssistantCard(TYPE_GUIDE, item);
    }

    /** 卡片数据追加在完整回复末尾落库 */
    public static String wrapContent(String content, List<AssistantCard> cards) {
        if (cards == null || cards.isEmpty()) {
            return content;
        }
        String json = JsonUtils.toJson(cards);
        return json == null ? content : content + "\n" + MARKER_PREFIX + json + MARKER_SUFFIX;
    }

    /** 剥离 LF_CARDS 注释块后的正文（无标记原样返回） */
    public static String stripContent(String content) {
        if (content == null || content.isBlank()) {
            return content == null ? "" : content.trim();
        }
        return MARKER_PATTERN.matcher(content).replaceAll("").trim();
    }

    /** 解析 content 中的卡片数据（无标记/解析失败返回空列表，历史回放降级不报错） */
    public static List<AssistantCard> parseCards(String content) {
        if (content == null || content.isBlank()) {
            return List.of();
        }
        Matcher matcher = MARKER_PATTERN.matcher(content);
        if (matcher.find()) {
            List<AssistantCard> cards = JsonUtils.parseList(matcher.group(1), AssistantCard.class);
            return cards == null ? List.of() : cards;
        }
        return List.of();
    }
}
