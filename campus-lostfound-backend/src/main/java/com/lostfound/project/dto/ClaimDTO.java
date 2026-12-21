package com.lostfound.project.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 认领申请行（我发起的 / 审核队列通用）
 * 时间线四要素（状态/理由/双确认时间）齐全；证件卡类标题展示侧脱敏，staff 视角返回原文
 */
@Data
public class ClaimDTO {

    private Long id;

    private String claimNo;

    /** 0 待验证 / 1 验证通过 / 2 已拒绝 / 3 已归还 / 4 已关闭 */
    private Integer status;

    private String statusLabel;

    /** 物品独有特征描述 */
    private String featureDesc;

    /** 审核理由（通过=核验意见 / 拒绝=拒绝理由 / 关闭=被抢先原因，按状态归一） */
    private String auditReason;

    /** 争议标记（0 无 / 1 争议中 / 2 已仲裁，管理端仲裁列表消费） */
    private Integer dispute;

    private LocalDateTime createTime;

    private LocalDateTime verifyTime;

    /** 核验方式（feature 特征描述核验 / credential 证件核验） */
    private String verifyType;

    private String verifyTypeLabel;

    private String verifierName;

    /** 是否已完成证件核验留痕（非 staff 视角不展开留痕明细） */
    private Boolean credentialVerified;

    /** 证件核验留痕明细（仅 staff 视角返回） */
    private CredentialCheck credentialCheck;

    private LocalDateTime handoverTime;

    private LocalDateTime receiveTime;

    /** 当前登录人是否已对该单发表感谢（已归还单的"写感谢"入口控制） */
    private Boolean thankedByMe;

    /** 该招领当前待验证申请总数（含本条，审核队列竞争提示） */
    private Integer pendingCount;

    /** AI 辅助比对建议（仅审核方视角返回，申请人对自己的申请不可见） */
    private ClaimAiAdvice aiAdvice;

    private ApplicantVO applicant;

    private FoundBriefVO foundItem;

    /** 关联寻物启事（从匹配报告发起时携带，可空） */
    private LostBriefVO lostItem;

    @Data
    public static class ApplicantVO {

        private Long userId;

        private String nickname;

        private String avatar;

        /** user / staff / admin */
        private String role;

        /** 学号/工号（仅 staff 审核视角返回，用于证件核验对照） */
        private String studentNo;

        /** 院系（仅 staff 审核视角返回） */
        private String department;
    }

    @Data
    public static class FoundBriefVO {

        private Long id;

        /** 证件卡类对非 staff 脱敏 */
        private String title;

        private String coverImage;

        private Integer imageCount;

        private String categoryName;

        private Boolean sensitive;

        /** 招领信息状态（1 招领中 / 2 待认领 / 3 已归还 / 4 已关闭） */
        private Integer status;

        private String statusLabel;

        /** user 用户发布 / staff 招领处代管 */
        private String source;

        private LocalDateTime pickupTime;

        private String locationName;
    }

    @Data
    public static class LostBriefVO {

        private Long id;

        private String title;

        private LocalDateTime lostTime;

        /** 1 寻找中 / 2 已找到 / 3 已关闭 */
        private Integer status;

        private String statusLabel;
    }
}
