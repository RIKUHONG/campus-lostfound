package com.lostfound.project.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 大厅分页查询（招领大厅 / 寻物大厅同构；公开接口，无需登录态）
 * 时间段按业务时间过滤（拾获时间 / 丢失时间），排序"最新"按发布时间
 */
@Data
public class ItemHallQuery {

    private Integer pageNum = 1;

    private Integer pageSize = 12;

    /** 分类筛选（选大类自动归并其全部子类） */
    private Long categoryId;

    /** 地点筛选（选校区自动归并其下建筑/区域） */
    private Long locationId;

    /** 近 N 天（3/7/30，按拾获/丢失时间过滤；自定义日期优先于此参数） */
    private Integer days;

    /** 自定义起始日期（yyyy-MM-dd，含当日） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate beginDate;

    /** 自定义截止日期（yyyy-MM-dd，含当日） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    /** 关键词（标题 / 描述 / AI 识别特征 LIKE） */
    private String keyword;

    /** 排序：latest 最新发布（默认）/ hot 最热浏览 */
    private String sort;
}
