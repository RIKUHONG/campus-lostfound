package com.lostfound.project.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lostfound.project.common.Result;
import com.lostfound.project.dto.AuditActionRequest;
import com.lostfound.project.dto.ItemAuditDTO;
import com.lostfound.project.dto.ItemAuditDetailDTO;
import com.lostfound.project.dto.ItemAuditQuery;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.security.SecurityUtils;
import com.lostfound.project.security.annotation.RequireRole;
import com.lostfound.project.service.AuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 管理端内容审核与信息生命周期接口（审核人一律从登录态获取）
 */
@Tag(name = "管理端-内容审核", description = "待审队列 / 审核动作 / 违规下架 / 生命周期总览")
@RestController
@RequestMapping("/admin/audit")
@RequiredArgsConstructor
@Validated
@RequireRole("admin")
public class AdminAuditController {

    private final AuditService auditService;

    @Operation(summary = "生命周期分页", description = "type=found/lost；状态/关键词/分类/校区/来源/提交时间组合筛选")
    @GetMapping("/page")
    public Result<Page<ItemAuditDTO>> page(@RequestParam String type, ItemAuditQuery query) {
        return Result.success(auditService.page(type, query));
    }

    @Operation(summary = "两类信息各状态计数", description = "状态 tab 角标数据源，与真实数据实时一致")
    @GetMapping("/counts")
    public Result<Map<String, List<AuditService.StatusCount>>> counts() {
        return Result.success(auditService.counts());
    }

    @Operation(summary = "审核详情预览", description = "原文/图片组/AI 特征/敏感词命中/发布者与审核留痕一次返回")
    @GetMapping("/{type}/{id}")
    public Result<ItemAuditDetailDTO> detail(@PathVariable String type, @PathVariable Long id) {
        return Result.success(auditService.detail(type, id));
    }

    @Operation(summary = "审核招领信息", description = "action=pass 通过上架并触发自动匹配 / reject 驳回关闭（理由必填）/ takedown 违规下架（理由必填）")
    @PutMapping("/found/{id}")
    public Result<Void> auditFound(@PathVariable Long id, @Valid @RequestBody AuditActionRequest request) {
        auditService.audit("found", id, request, currentUserId());
        return Result.success(actionMessage(request.getAction()), null);
    }

    @Operation(summary = "审核寻物启事", description = "动作语义与招领一致（寻物关闭状态为 3）")
    @PutMapping("/lost/{id}")
    public Result<Void> auditLost(@PathVariable Long id, @Valid @RequestBody AuditActionRequest request) {
        auditService.audit("lost", id, request, currentUserId());
        return Result.success(actionMessage(request.getAction()), null);
    }

    private String actionMessage(String action) {
        return switch (action == null ? "" : action) {
            case "pass" -> "已通过审核，信息现已上架";
            case "reject" -> "已驳回，发布者将收到站内信通知";
            case "takedown" -> "已违规下架，发布者将收到站内信通知";
            default -> "操作已完成";
        };
    }

    private Long currentUserId() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
        return userId;
    }
}
