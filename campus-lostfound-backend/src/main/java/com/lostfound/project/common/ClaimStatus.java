package com.lostfound.project.common;

import java.util.Map;

/**
 * 认领申请状态机常量（claim.status）
 * 0 待验证 → 1 验证通过 / 2 已拒绝（必填拒绝理由）→ 3 已归还（双确认后）
 * 被抢先（他人申请先通过）→ 4 已关闭
 */
public final class ClaimStatus {

    private ClaimStatus() {
    }

    /** 待验证（申请人已提交，等待拾获方/招领处审核） */
    public static final int PENDING = 0;
    /** 验证通过（独有特征/证件核验通过，等待双确认归还） */
    public static final int VERIFIED = 1;
    /** 已拒绝（特征不符或证件核验未通过，必填 reject_reason） */
    public static final int REJECTED = 2;
    /** 已归还（拾获方交还 + 认领方确认收到，双确认完成） */
    public static final int RETURNED = 3;
    /** 已关闭（他人申请先通过，自动关闭并通知申请人） */
    public static final int CLOSED = 4;

    /** 争议标记：无争议 */
    public static final int DISPUTE_NONE = 0;
    /** 争议标记：申请人已发起争议，等待平台仲裁 */
    public static final int DISPUTE_OPEN = 1;
    /** 争议标记：平台已仲裁（留痕见 claim.arb_record） */
    public static final int DISPUTE_RESOLVED = 2;

    private static final Map<Integer, String> LABELS = Map.of(
            PENDING, "待验证",
            VERIFIED, "验证通过",
            REJECTED, "已拒绝",
            RETURNED, "已归还",
            CLOSED, "已关闭"
    );

    private static final Map<Integer, String> DISPUTE_LABELS = Map.of(
            DISPUTE_NONE, "无争议",
            DISPUTE_OPEN, "争议中",
            DISPUTE_RESOLVED, "已仲裁"
    );

    /** 状态中文标签（未知状态返回原值字符串） */
    public static String label(int status) {
        return LABELS.getOrDefault(status, String.valueOf(status));
    }

    /** 争议标记中文标签（未知值返回原值字符串） */
    public static String disputeLabel(int dispute) {
        return DISPUTE_LABELS.getOrDefault(dispute, String.valueOf(dispute));
    }
}
