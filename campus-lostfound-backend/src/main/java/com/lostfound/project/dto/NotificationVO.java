package com.lostfound.project.dto;

import lombok.Data;

/**
 * 站内消息视图（消息中心列表、铃铛下拉与 WebSocket 推送共用口径）
 * 时间统一格式化为 yyyy-MM-dd HH:mm:ss 字符串，避免半截时间串
 */
@Data
public class NotificationVO {

    private Long id;

    /** 类型（MATCH/AUDIT/CLAIM/RETURN/NOTICE/SYSTEM） */
    private String type;

    /** 类型中文标签 */
    private String typeLabel;

    private String title;

    private String content;

    /** 关联业务类型（found/lost/claim/match/notice） */
    private String bizType;

    /** 关联业务ID（前端据此跳转详情） */
    private Long bizId;

    /** 已读（0-未读, 1-已读） */
    private Integer isRead;

    /** 创建时间 yyyy-MM-dd HH:mm:ss */
    private String createTime;

    /** 阅读时间 yyyy-MM-dd HH:mm:ss */
    private String readTime;
}
