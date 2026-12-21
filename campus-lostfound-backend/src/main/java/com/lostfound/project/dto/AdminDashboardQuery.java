package com.lostfound.project.dto;

import lombok.Data;

/**
 * 管理端全局看板查询（时间范围 / 分类 / 地点可组合，联动全部图表）
 */
@Data
public class AdminDashboardQuery {

    /** 时间范围：30d 近30天（按日）/ quarter 近3月（按7日）/ half 近半年（按月），缺省 30d */
    private String range;

    /** 分类筛选（选大类自动归并其全部子类） */
    private Long categoryId;

    /** 地点筛选（选校区自动归并其全部子级） */
    private Long locationId;
}
