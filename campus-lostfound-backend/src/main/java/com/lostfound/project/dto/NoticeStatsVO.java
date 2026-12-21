package com.lostfound.project.dto;

import lombok.Data;

/**
 * 公告运营侧统计（列表页分段计数与侧栏指标，真实聚合）
 */
@Data
public class NoticeStatsVO {

    private Long total;

    private Long online;

    private Long offline;

    private Long top;

    private Long platform;

    private Long staff;
}
