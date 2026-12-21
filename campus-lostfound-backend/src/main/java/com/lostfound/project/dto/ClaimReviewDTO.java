package com.lostfound.project.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 认领审核三栏对照详情（申请人描述 / 物品登记描述+图片 / AI 识别特征）
 * 附 AI 辅助比对建议与审核上下文（可审性/证件核验要求/留痕），视角感知脱敏：
 * 证件卡类标题与描述仅 staff 可见原文，其余视角与大厅/详情同口径脱敏
 */
@Data
public class ClaimReviewDTO {

    private Long id;

    private String claimNo;

    private Integer status;

    private String statusLabel;

    private LocalDateTime createTime;

    private Integer dispute;

    // ==================== 栏一：申请人提交 ====================

    private String featureDesc;

    private ClaimDTO.ApplicantVO applicant;

    /** 关联寻物启事（可空）：标题/丢失时间/描述摘要，辅助判断申请人描述的可信度 */
    private LostEvidenceVO lostItem;

    // ==================== 栏二：物品登记描述 + 图片 ====================

    private FoundEvidenceVO foundItem;

    // ==================== 栏三：AI 识别特征 ====================

    private ClaimAiAdvice aiAdvice;

    // ==================== 审核上下文与留痕 ====================

    private AuditContextVO audit;

    /** 验证通过后的约定归还联系信息（申请人档案：领取地址 + 脱敏手机号），仅拾获方/staff/admin 可见 */
    private HandoverContactVO handoverContact;

    @Data
    public static class HandoverContactVO {

        /** 领取地址（user_profile.address，档案未填时为空由前端引导线下协商） */
        private String address;

        /** 联系电话（脱敏展示，如 1381****234） */
        private String contactPhone;

        /** 院系/部门（辅助确认身份） */
        private String department;
    }

    @Data
    public static class LostEvidenceVO {

        private Long id;

        private String title;

        private LocalDateTime lostTime;

        private String locationName;

        /** 描述摘要（截断 200 字） */
        private String description;
    }

    @Data
    public static class FoundEvidenceVO {

        private Long id;

        private String title;

        private String description;

        /** 全部图片（画廊预览） */
        private List<String> images;

        private String categoryName;

        private Boolean sensitive;

        private Integer status;

        private String statusLabel;

        private String source;

        private LocalDateTime pickupTime;

        private String locationName;

        private String locationDetail;

        /** 招领处代管时的保管位置脱敏提示（如"已交至失物招领处"） */
        private String keeperHint;

        /** 发布时视觉识别特征快照（可空，无记录时前端显示"手动登记"） */
        private VisionResult aiFeatures;
    }

    @Data
    public static class AuditContextVO {

        /** 当前视角是否可执行审核 */
        private Boolean canAudit;

        /** owner 拾获者本人 / staff 招领处 / none 无权 */
        private String auditRole;

        /** 证件卡类认领是否必须由 staff 核验 */
        private Boolean credentialRequired;

        /** 不可审原因（如"证件类需由失物招领处核验"） */
        private String deniedReason;

        private LocalDateTime verifyTime;

        private String verifierName;

        private String verifyType;

        private String verifyTypeLabel;

        /** 审核理由（通过=核验意见 / 拒绝=拒绝理由） */
        private String auditReason;

        /** 证件核验留痕（仅 staff 视角返回） */
        private CredentialCheck credentialCheck;

        private LocalDateTime handoverTime;

        private LocalDateTime receiveTime;

        /** 当前视角可执行"确认交还"（拾获者本人或 staff，且待己方确认） */
        private Boolean canHandover;

        /** 当前视角可执行"确认收到"（申请人本人，且待己方确认） */
        private Boolean canReceive;

        /** 当前登录人是否已对该单发表感谢 */
        private Boolean thankedByMe;

        /** 该招领当前待验证申请总数（含本条） */
        private Integer pendingCount;
    }
}
