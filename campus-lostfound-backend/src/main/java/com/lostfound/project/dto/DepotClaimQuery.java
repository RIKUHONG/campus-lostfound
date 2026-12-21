package com.lostfound.project.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 认领记录导出查询（staff 数据范围：招领处代管 + 证件卡类全部认领）
 */
@Data
public class DepotClaimQuery {

    /** 状态筛选（null 查全部） */
    private Integer status;

    /** 关键词（认领单号 / 申请人 / 物品名称） */
    private String keyword;

    /** 申请起始日期（yyyy-MM-dd，含当日） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate beginDate;

    /** 申请截止日期（yyyy-MM-dd，含当日） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;
}
