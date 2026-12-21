package com.lostfound.project.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 匹配结果中物品条目的摘要卡片数据（SSE result 事件与"我的匹配"列表共用）
 * 证件卡类标题与地点补充说明已脱敏；ended 标注对侧流程是否已结束
 */
@Data
public class MatchItemSummary {

    /** 条目类型：found-拾获招领 / lost-寻物启事 */
    private String itemType;

    private Long id;

    /** 标题（证件卡类脱敏后） */
    private String title;

    /** 首图（无图为 null，前端按分类占位） */
    private String coverImage;

    private Integer imageCount;

    private Long categoryId;

    /** 分类全路径（如 电子设备-耳机） */
    private String categoryName;

    /** 地点全路径（如 主校区/图书馆） */
    private String locationName;

    /** 地点补充说明（证件卡类脱敏后） */
    private String locationDetail;

    /** 物品时间（招领=拾获时间 / 寻物=丢失时间） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime itemTime;

    /** 时间字段语义（拾获时间 / 丢失时间） */
    private String timeLabel;

    private Integer status;

    private String statusLabel;

    /** 是否证件卡类 */
    private Boolean sensitive;

    /** 流程是否已结束（已归还/已关闭/已找到，匹配报告仅可回看） */
    private Boolean ended;
}
