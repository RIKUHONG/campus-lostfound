package com.lostfound.project.common;

import java.util.Map;

/**
 * 站内消息类型常量（notification.type，同时用于 WebSocket 推送事件）
 */
public final class NotifyType {

    private NotifyType() {
    }

    /** 匹配命中（总分 ≥ 推送阈值，双发寻物用户与拾获方） */
    public static final String MATCH = "MATCH";
    /** 审核结果（通过/驳回/违规下架） */
    public static final String AUDIT = "AUDIT";
    /** 认领动态（申请提交/验证通过/已拒绝/已被他人认领） */
    public static final String CLAIM = "CLAIM";
    /** 归还提醒（双确认交还/收到确认） */
    public static final String RETURN = "RETURN";
    /** 公告（平台公告/招领处通知上线全站推送） */
    public static final String NOTICE = "NOTICE";
    /** 系统通知 */
    public static final String SYSTEM = "SYSTEM";

    private static final Map<String, String> LABELS = Map.of(
            MATCH, "匹配命中",
            AUDIT, "审核结果",
            CLAIM, "认领动态",
            RETURN, "归还提醒",
            NOTICE, "公告",
            SYSTEM, "系统通知"
    );

    /** 类型中文标签（未知类型返回原值） */
    public static String label(String type) {
        return LABELS.getOrDefault(type, type);
    }
}
