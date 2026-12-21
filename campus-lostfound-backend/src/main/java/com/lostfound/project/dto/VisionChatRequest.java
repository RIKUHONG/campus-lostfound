package com.lostfound.project.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 视觉多模态模型请求体（OpenAI 兼容 /v1/chat/completions）
 * 与对话用 OpenAiCompatibleRequest 区分：user 消息 content 为内容块数组（text + image_url）
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class VisionChatRequest {

    /** 模型名称 */
    private String model;

    /** 消息列表 */
    private List<Message> messages;

    /** 采样温度 */
    private Double temperature;

    /** 最大生成 token 数 */
    @JsonProperty("max_tokens")
    private Integer maxTokens;

    /** 是否流式（视觉识别为一次性返回） */
    private Boolean stream;

    /**
     * 消息对象：content 为纯文本（system）或内容块数组（user 多模态）
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Message {

        private String role;

        /** String 或 List&lt;ContentPart&gt;，由 Jackson 按实际类型序列化 */
        private Object content;

        public static Message system(String text) {
            return new Message("system", text);
        }

        public static Message multimodalUser(String text, String imageUrl) {
            return new Message("user", List.of(
                    ContentPart.text(text),
                    ContentPart.imageUrl(imageUrl)));
        }
    }

    /**
     * 内容块：{"type":"text","text":"..."} 或 {"type":"image_url","image_url":{"url":"..."}}
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ContentPart {

        /** 块类型：text / image_url */
        private String type;

        /** 文本块内容 */
        private String text;

        /** 图片块内容 */
        @JsonProperty("image_url")
        private ImageUrl imageUrl;

        public static ContentPart text(String text) {
            return new ContentPart("text", text, null);
        }

        public static ContentPart imageUrl(String url) {
            return new ContentPart("image_url", null, new ImageUrl(url));
        }

        @Data
        @NoArgsConstructor
        @AllArgsConstructor
        public static class ImageUrl {
            /** 图片公网 URL 或 data:image/...;base64,... */
            private String url;
        }
    }
}
