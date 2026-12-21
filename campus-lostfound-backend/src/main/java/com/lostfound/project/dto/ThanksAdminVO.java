package com.lostfound.project.dto;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.Data;

/**
 * 感谢墙运营聚合结果（筛选列表 + 全量次级统计，统计口径恒为全部未删除记录）
 */
@Data
public class ThanksAdminVO {

    private Page<ThanksVO> page;

    /** 全部感谢（含隐藏） */
    private Long totalCount;

    /** 前台可见（未隐藏） */
    private Long visibleCount;

    private Long featuredCount;

    private Long hiddenCount;

    /** 平均星级（一位小数） */
    private Double avgRating;
}
