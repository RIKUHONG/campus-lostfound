package com.lostfound.project.dto;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.Data;

import java.util.Map;

/**
 * 台账分页结果（三态 tab 计数 + 逾期预警横幅数据）
 */
@Data
public class DepotPageVO {

    private Page<DepotItemVO> page;

    /** 各状态计数（key：0 在库 / 1 已领出 / 2 逾期上交），随当前筛选条件联动 */
    private Map<Integer, Long> statusCounts;

    /** 在库且剩余保管天数 ≤ warnDays 的预警件数（含已到期待扫描） */
    private Integer warnCount;

    /** 预警阈值（剩余天数 ≤ 7 视为预警） */
    private Integer warnDays;

    /** 当前配置的保管天数（sys_config[depot.overdue.days]） */
    private Integer overdueDays;
}
