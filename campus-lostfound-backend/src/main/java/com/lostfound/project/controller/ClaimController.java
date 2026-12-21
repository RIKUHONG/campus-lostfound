package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.ClaimAiAdvice;
import com.lostfound.project.dto.ClaimAuditRequest;
import com.lostfound.project.dto.ClaimCreateRequest;
import com.lostfound.project.dto.ClaimPageVO;
import com.lostfound.project.dto.ClaimQuery;
import com.lostfound.project.dto.ClaimReviewDTO;
import com.lostfound.project.dto.ClaimSaveResult;
import com.lostfound.project.dto.ReturnConfirmResult;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.security.SecurityUtils;
import com.lostfound.project.security.annotation.RequireRole;
import com.lostfound.project.service.ClaimService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认领申请与审核接口（防冒领核心；申请人/审核人一律从登录态获取）
 */
@Tag(name = "认领申请", description = "提交申请 / 双向队列 / 三栏对照审核 / AI 比对建议 / 争议标记 / 证件核验记录")
@RestController
@RequestMapping("/claim")
@RequiredArgsConstructor
@Validated
public class ClaimController {

    private final ClaimService claimService;

    @Operation(summary = "提交认领申请", description = "独有特征描述必填（10-500 字）；禁止认领自己发布的信息；"
            + "同人同物仅一条待验证申请；可关联本人寻找中的寻物启事；证件卡类返回 sensitiveTip")
    @PostMapping
    public Result<ClaimSaveResult> create(@Valid @RequestBody ClaimCreateRequest request) {
        return Result.success("认领申请已提交，等待核验", claimService.create(request, currentUserId()));
    }

    @Operation(summary = "我发起的认领申请", description = "认领中心'我发起的'时间线数据源，含状态/审核理由/双确认时间")
    @GetMapping("/mine")
    public Result<ClaimPageVO> mine(ClaimQuery query) {
        return Result.success(claimService.mine(query, currentUserId()));
    }

    @Operation(summary = "我收到的认领审核队列", description = "我发布的招领收到的申请；证件卡类仅可查看（审核权在招领处）；"
            + "待验证 tab 先进先审，含各状态计数与同物品竞争数")
    @GetMapping("/received")
    public Result<ClaimPageVO> received(ClaimQuery query) {
        return Result.success(claimService.received(query, currentUserId()));
    }

    @Operation(summary = "staff 认领审核队列", description = "招领处代管 + 证件卡类全部认领；sensitiveOnly=true 仅看证件类")
    @RequireRole("staff")
    @GetMapping("/staff/queue")
    public Result<ClaimPageVO> staffQueue(ClaimQuery query) {
        return Result.success(claimService.staffQueue(query, currentUserId()));
    }

    @Operation(summary = "证件核验留痕记录", description = "credential_check 非空的认领记录（核验人/学号/姓名/结论/时间）")
    @RequireRole("staff")
    @GetMapping("/credential/records")
    public Result<ClaimPageVO> credentialRecords(ClaimQuery query) {
        return Result.success(claimService.credentialRecords(query));
    }

    @Operation(summary = "认领审核详情（三栏对照）", description = "申请人描述 / 物品登记描述+图片 / AI 识别特征 + 审核上下文；"
            + "证件卡类原文仅 staff 可见；AI 建议仅审核方可见")
    @GetMapping("/{id}")
    public Result<ClaimReviewDTO> review(@PathVariable Long id) {
        return Result.success(claimService.review(id, currentUserId(), SecurityUtils.isStaff(), SecurityUtils.isAdmin()));
    }

    @Operation(summary = "审核认领申请", description = "action=pass/reject，理由必填；证件卡类仅 staff 可审且必须携带核验留痕"
            + "（学号/工号+姓名+卡面一致性）；通过后招领转待认领、其余待验证申请自动关闭并站内信通知")
    @PutMapping("/{id}/audit")
    public Result<Void> audit(@PathVariable Long id, @Valid @RequestBody ClaimAuditRequest request) {
        claimService.audit(id, request, currentUserId(), SecurityUtils.isStaff());
        return Result.success(auditMessage(request.getAction()), null);
    }

    @Operation(summary = "AI 辅助比对建议", description = "仅审核方可触发；计入 chat 限流；失败返回 available=false（AI 比对暂不可用），"
            + "不阻塞人工审核；已生成过的建议直接复用")
    @PostMapping("/{id}/ai-advice")
    public Result<ClaimAiAdvice> aiAdvice(@PathVariable Long id) {
        return Result.success(claimService.requestAiAdvice(id, currentUserId(), SecurityUtils.isStaff()));
    }

    @Operation(summary = "发起争议", description = "被拒绝申请人将 dispute 置 1，管理端仲裁列表（TASK020）消费")
    @PutMapping("/{id}/dispute")
    public Result<Void> dispute(@PathVariable Long id) {
        claimService.markDispute(id, currentUserId());
        return Result.success("已发起争议，平台仲裁流程将介入", null);
    }

    @Operation(summary = "双确认一：确认交还", description = "拾获方（found.user_id）或 staff 确认已交还并记 handover_time；"
            + "认领方调用被拒（403）；两时间均非空时触发归还联动（claim/found/lost/depot 同一事务）")
    @PutMapping("/{id}/handover")
    public Result<ReturnConfirmResult> handover(@PathVariable Long id) {
        ReturnConfirmResult result = claimService.handover(id, currentUserId(), SecurityUtils.isStaff());
        return Result.success(result.getReturned() != null && result.getReturned()
                ? "双确认完成，归还流程已结束" : "已确认交还，等待认领方确认收到", result);
    }

    @Operation(summary = "双确认二：确认收到", description = "认领申请人确认已收到并记 receive_time；仅申请人本人可确认；"
            + "两时间均非空时触发归还联动")
    @PutMapping("/{id}/receive")
    public Result<ReturnConfirmResult> receive(@PathVariable Long id) {
        ReturnConfirmResult result = claimService.receive(id, currentUserId());
        return Result.success(result.getReturned() != null && result.getReturned()
                ? "双确认完成，归还流程已结束" : "已确认收到，等待拾获方确认交还", result);
    }

    private String auditMessage(String action) {
        return "pass".equals(action) ? "已通过验证，其余待验证申请已自动关闭并通知申请人"
                : "已拒绝，申请人将收到站内信通知，可重新申请";
    }

    private Long currentUserId() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
        return userId;
    }
}
