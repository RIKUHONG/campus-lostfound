package com.lostfound.project.common;

import java.util.Map;

/**
 * 物品信息状态机常量（招领 found_item / 寻物 lost_item）
 * 全项目唯一事实源，状态流转见开发清单第三节。
 */
public final class ItemStatus {

    private ItemStatus() {
    }

    // ==================== 招领信息 found_item.status ====================
    // 0 待审核 → 1 招领中 → 2 待认领（存在验证通过的认领申请，等待双确认）→ 3 已归还
    // 任意状态可 → 4 已关闭（违规下架 / 主动关闭 / 实物逾期上交）

    /** 待审核（发布后等待管理端审核） */
    public static final int FOUND_AUDITING = 0;
    /** 招领中（审核通过，大厅可见，等待失主） */
    public static final int FOUND_OPEN = 1;
    /** 待认领（已有验证通过的认领申请，等待双确认归还） */
    public static final int FOUND_CLAIMING = 2;
    /** 已归还（双确认完成） */
    public static final int FOUND_RETURNED = 3;
    /** 已关闭（违规下架 / 主动关闭 / 实物逾期上交） */
    public static final int FOUND_CLOSED = 4;

    // ==================== 寻物信息 lost_item.status ====================
    // 0 待审核 → 1 寻找中 → 2 已找到（关联命中招领，回写 matched_found_id）
    // 可 → 3 已关闭

    /** 待审核（发布后等待管理端审核） */
    public static final int LOST_AUDITING = 0;
    /** 寻找中（审核通过，大厅可见） */
    public static final int LOST_SEARCHING = 1;
    /** 已找到（关联命中招领，双确认归还后回写） */
    public static final int LOST_FOUND = 2;
    /** 已关闭（违规下架 / 主动关闭） */
    public static final int LOST_CLOSED = 3;

    private static final Map<Integer, String> FOUND_LABELS = Map.of(
            FOUND_AUDITING, "待审核",
            FOUND_OPEN, "招领中",
            FOUND_CLAIMING, "待认领",
            FOUND_RETURNED, "已归还",
            FOUND_CLOSED, "已关闭"
    );

    private static final Map<Integer, String> LOST_LABELS = Map.of(
            LOST_AUDITING, "待审核",
            LOST_SEARCHING, "寻找中",
            LOST_FOUND, "已找到",
            LOST_CLOSED, "已关闭"
    );

    /** 招领状态中文标签（未知状态返回原值字符串） */
    public static String foundLabel(int status) {
        return FOUND_LABELS.getOrDefault(status, String.valueOf(status));
    }

    /** 寻物状态中文标签（未知状态返回原值字符串） */
    public static String lostLabel(int status) {
        return LOST_LABELS.getOrDefault(status, String.valueOf(status));
    }
}
