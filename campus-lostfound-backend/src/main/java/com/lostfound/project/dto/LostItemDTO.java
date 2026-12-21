package com.lostfound.project.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 寻物启事列表行 DTO（我的发布 / 寻物大厅共用；证件卡类 title 与 summary 已在组装时脱敏，库存原文）
 */
@Data
public class LostItemDTO {

    private Long id;

    /** 标题（证件卡类脱敏后） */
    private String title;

    /** 描述摘要（大厅卡片展示，证件卡类脱敏后截断） */
    private String summary;

    /** 首图（无图为 null，前端按分类占位） */
    private String coverImage;

    private Integer imageCount;

    private Long categoryId;

    /** 分类全路径（如 电子设备-耳机） */
    private String categoryName;

    private Long locationId;

    /** 地点全路径（如 主校区/图书馆） */
    private String locationName;

    private String locationDetail;

    private Integer status;

    private String statusLabel;

    /** 是否证件卡类（前端据此展示脱敏提示） */
    private Boolean sensitive;

    /** 丢失时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lostTime;

    private Integer viewCount;

    /** 审核驳回理由（被驳回后本人可见） */
    private String rejectReason;

    /** 关闭原因（主动关闭/违规下架） */
    private String closeReason;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
