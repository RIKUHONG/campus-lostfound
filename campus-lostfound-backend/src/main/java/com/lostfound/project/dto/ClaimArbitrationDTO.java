package com.lostfound.project.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 仲裁工作台详情：完整证据链（双方描述 / 物品登记 / AI 建议 / 审核记录 / 核验留痕 /
 * 双确认时间 / 历史仲裁留痕 / 同物品全部申请人）+ 可执行动作上下文，admin 视角返回原文
 */
@Data
public class ClaimArbitrationDTO {

    private Long id;

    private String claimNo;

    private Integer status;

    private String statusLabel;

    private Integer dispute;

    private String disputeLabel;

    private LocalDateTime createTime;

    // ==================== 当事人与证据 ====================

    /** 争议申请人（含学号/院系档案，admin 核验对照用） */
    private ClaimDTO.ApplicantVO applicant;

    /** 争议申请人提交的独有特征描述 */
    private String featureDesc;

    /** 拾获方（招领发布者） */
    private ClaimDTO.ApplicantVO owner;

    /** 关联寻物启事证据（可空） */
    private ClaimReviewDTO.LostEvidenceVO lostItem;

    /** 物品登记证据（描述 + 图片 + AI 识别特征，admin 视角不脱敏） */
    private ClaimReviewDTO.FoundEvidenceVO foundItem;

    private ClaimAiAdvice aiAdvice;

    // ==================== 审核记录与核验留痕 ====================

    private AuditTrailVO audit;

    /** 历史仲裁留痕（含本次动作前的全部记录，时间正序） */
    private List<ArbRecordEntry> arbRecords;

    /** 同一招领物品的全部认领申请（判定归属的候选对象，时间正序） */
    private List<PeerClaimVO> peers;

    // ==================== 动作上下文 ====================

    /** 当前是否可执行"强制判定归属"（物品未归还且未关闭） */
    private Boolean canAward;

    /** 当前是否可执行"关闭双方"（存在待验证/验证通过中的申请） */
    private Boolean canClose;

    /** 不可执行原因（已归还/已关闭/无进行中申请） */
    private String deniedReason;

    @Data
    public static class AuditTrailVO {

        private LocalDateTime verifyTime;

        private String verifierName;

        private String verifyType;

        private String verifyTypeLabel;

        /** 审核理由（通过=核验意见 / 拒绝·关闭=理由） */
        private String auditReason;

        /** 证件核验留痕（admin 视角返回） */
        private CredentialCheck credentialCheck;

        private LocalDateTime handoverTime;

        private LocalDateTime receiveTime;
    }

    @Data
    public static class PeerClaimVO {

        private Long id;

        private String claimNo;

        private Integer status;

        private String statusLabel;

        private Integer dispute;

        private String disputeLabel;

        private LocalDateTime createTime;

        private LocalDateTime verifyTime;

        /** 申请人提交的独有特征描述 */
        private String featureDesc;

        private ClaimDTO.ApplicantVO applicant;

        /** 是否当前争议单 */
        private Boolean current;

        /** 该申请是否可作为判定归属目标（状态 ∈ 待验证/已拒绝/已关闭） */
        private Boolean awardable;
    }
}
