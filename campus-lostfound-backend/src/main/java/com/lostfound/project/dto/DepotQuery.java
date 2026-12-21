package com.lostfound.project.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 台账列表 / 台账导出共用查询（三态 tab + 类别 / 关键词 / 时间筛选）
 */
@Data
public class DepotQuery {

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    /** 状态筛选（null 查全部：0 在库 / 1 已领出 / 2 逾期上交） */
    private Integer status;

    /** 分类筛选（选大类自动归并其全部子类） */
    private Long categoryId;

    /** 关键词（台账编号 / 物品名称 / 保管位置 LIKE） */
    private String keyword;

    /** 入库起始日期（yyyy-MM-dd，含当日） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate beginDate;

    /** 入库截止日期（yyyy-MM-dd，含当日） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;
}
