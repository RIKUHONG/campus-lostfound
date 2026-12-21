package com.lostfound.project.common;

import java.util.Map;

/**
 * 实物台账状态机常量（depot_item.status）
 * 0 在库 → 1 已领出（验证通过的认领完成领出登记）
 * 入库超过 sys_config[depot.overdue.days] 天未领出 → 2 逾期上交
 */
public final class DepotStatus {

    private DepotStatus() {
    }

    /** 在库（已登记保管，可在招领大厅关联展示） */
    public static final int IN_STOCK = 0;
    /** 已领出（凭验证通过的认领申请领出，记 outbound_time） */
    public static final int OUTBOUND = 1;
    /** 逾期上交（超期未认领，线下处理，关联招领信息从大厅隐藏） */
    public static final int OVERDUE = 2;

    private static final Map<Integer, String> LABELS = Map.of(
            IN_STOCK, "在库",
            OUTBOUND, "已领出",
            OVERDUE, "逾期上交"
    );

    /** 状态中文标签（未知状态返回原值字符串） */
    public static String label(int status) {
        return LABELS.getOrDefault(status, String.valueOf(status));
    }
}
