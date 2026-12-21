package com.lostfound.project.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 内容审核/生命周期列表查询（type 由接口路径区分 found / lost）
 */
@Data
public class ItemAuditQuery {

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    /** 状态筛选（null 查全部；招领 0-4 / 寻物 0-3） */
    private Integer status;

    /** 关键词（标题 / 描述 / 地点补充说明 LIKE） */
    private String keyword;

    /** 分类筛选（选大类自动归并其全部子类） */
    private Long categoryId;

    /** 地点校区筛选（含子级归并，null 查全部） */
    private Long locationId;

    /** 来源筛选（user-用户发布 / staff-招领处入库，仅招领有效） */
    private String source;

    /** 提交时间起（yyyy-MM-dd） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate beginDate;

    /** 提交时间止（yyyy-MM-dd，含当日） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;
}
