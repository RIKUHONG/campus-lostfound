package com.lostfound.project.dto;

import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 未读统计：总数 + 按类型细分（铃铛角标与消息中心类型导航共用）
 */
@Data
public class UnreadStats {

    private Long total;

    /** type → 未读数（固定按 MATCH/AUDIT/CLAIM/RETURN/NOTICE/SYSTEM 顺序补齐 0） */
    private Map<String, Long> byType = new LinkedHashMap<>();
}
