package com.lostfound.project.config.seed;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 种子数据上下文：跨阶段共享的实体 ID 索引（键为种子内部代号）与统一基准时间。
 * 认领/匹配/台账等关联记录一律经此引用代码变量回填，不写死数据库自增 ID；
 * 时间基于启动时刻相对回溯（daysAgo），保证演示数据随部署时间保持"新鲜"
 */
public class SeedContext {

    /** 用户 ID 索引（键为 username） */
    public final Map<String, Long> users = new HashMap<>();
    /** 招领信息 ID 索引（键为 F1/F2... 种子代号） */
    public final Map<String, Long> found = new HashMap<>();
    /** 寻物启事 ID 索引（键为 L1/L2... 种子代号） */
    public final Map<String, Long> lost = new HashMap<>();
    /** 匹配记录 ID 索引（键为 M1/M2... 种子代号） */
    public final Map<String, Long> matches = new HashMap<>();
    /** 认领申请 ID 索引（键为 C1/C2... 种子代号） */
    public final Map<String, Long> claims = new HashMap<>();
    /** 实物台账 ID 索引（键为 D1/D2... 种子代号） */
    public final Map<String, Long> depot = new HashMap<>();

    private final LocalDateTime now = LocalDateTime.now().withNano(0);

    /** n 天前的当前时刻 */
    public LocalDateTime daysAgo(long n) {
        return now.minusDays(n);
    }

    /** n 天前的指定时刻（固定时分秒，避免每次部署结果漂移） */
    public LocalDateTime daysAgo(long n, int hour, int minute) {
        return now.minusDays(n).withHour(hour).withMinute(minute).withSecond(0).withNano(0);
    }

    public LocalDateTime now() {
        return now;
    }
}
