package com.lostfound.project.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端内容审核/生命周期列表行 DTO（招领与寻物统一口径）
 * 管理端可见原文（证件卡类不脱敏，便于审核判断）；发布者与审核人信息一次组装
 */
@Data
public class ItemAuditDTO {

    private Long id;

    /** 信息类型（found-拾获招领 / lost-寻物启事） */
    private String type;

    /** 标题（管理端原文） */
    private String title;

    private String coverImage;

    private Integer imageCount;

    private Long categoryId;

    /** 分类全路径（如 电子设备-耳机） */
    private String categoryName;

    /** 地点 ID（校区/建筑，供前端回显筛选） */
    private Long locationId;

    /** 地点全路径（如 主校区/图书馆） */
    private String locationName;

    private String locationDetail;

    private Integer status;

    private String statusLabel;

    /** 是否证件卡类 */
    private Boolean sensitive;

    /** 来源（user-用户发布 / staff-招领处入库；寻物恒为 user 发布，值为 null 时前端按用户发布展示） */
    private String source;

    /** 关键时间（招领=拾获时间 / 寻物=丢失时间） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime itemTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private Integer viewCount;

    /** 驳回理由 */
    private String rejectReason;

    /** 关闭原因（违规下架 / 主动关闭） */
    private String closeReason;

    private Long auditUserId;

    /** 审核人昵称（未审核为 null） */
    private String auditUserName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime auditTime;

    /** 敏感词命中（标题 + 描述合并检查，供审核高亮与队列警示） */
    private List<String> sensitiveHits;

    private Publisher publisher;

    @Data
    public static class Publisher {

        private Long userId;

        private String nickname;

        private String avatar;

        /** 发布者角色（user / staff / admin） */
        private String role;
    }
}
