package com.lostfound.project.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 寻物助手历史消息 VO：assistant content 中的 LF_CARDS 注释块已剥离为 cards 字段
 */
@Data
public class AssistantMessageVO {

    private Long id;

    /** user / assistant */
    private String role;

    /** 正文（已剥离 LF_CARDS 标记） */
    private String content;

    /** 结构化卡片（assistant 消息可有，历史回放与实时推送渲染同一数据结构） */
    private List<AssistantCard> cards;

    /** Persistent execution trace: plan, tools, sources, usage and interrupted work. */
    private java.util.Map<String, Object> trace;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
