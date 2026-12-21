package com.lostfound.project.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 认领申请实体类（防冒领核心：独有特征描述 + 证件核验留痕 + 双确认）
 */
@Data
@TableName("claim")
public class Claim implements Serializable {

    /**
     * 认领申请ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 认领单号（CL+日期+序号，如 CL20260101000112）
     */
    private String claimNo;

    /**
     * 认领的招领信息ID
     */
    private Long foundItemId;

    /**
     * 关联寻物启事ID（从匹配报告发起时携带，可选）
     */
    private Long lostItemId;

    /**
     * 申请人用户ID
     */
    private Long applicantUserId;

    /**
     * 物品独有特征描述（防冒领必填）
     */
    private String featureDesc;

    /**
     * 状态（0-待验证, 1-验证通过, 2-已拒绝, 3-已归还, 4-已关闭）
     */
    private Integer status;

    /**
     * 拒绝理由（拒绝/被抢先关闭时记录）
     */
    private String rejectReason;

    /**
     * 审核理由（通过时的核验意见；通过/拒绝均必填理由）
     */
    private String auditReason;

    /**
     * AI 辅助比对建议JSON（advice/confidence/reason，仅供参考）
     */
    private String aiAdvice;

    /**
     * 审核人用户ID
     */
    private Long verifierUserId;

    /**
     * 审核时间
     */
    private LocalDateTime verifyTime;

    /**
     * 核验方式（feature-特征描述核验, credential-证件核验）
     */
    private String verifyType;

    /**
     * 证件核验留痕JSON（核验人/学号/姓名/一致性结论/时间）
     */
    private String credentialCheck;

    /**
     * 拾获方确认交还时间（双确认一）
     */
    private LocalDateTime handoverTime;

    /**
     * 认领方确认收到时间（双确认二）
     */
    private LocalDateTime receiveTime;

    /**
     * 争议标记（0-无争议, 1-申请人已发起争议）
     */
    private Integer dispute;

    /**
     * 仲裁留痕JSON（可多条追加：判定结果/说明/操作人/时间）
     */
    private String arbRecord;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 是否删除 (0-未删除, 1-已删除)
     */
    @TableLogic
    private Integer deleted = 0;

    private static final long serialVersionUID = 1L;
}
