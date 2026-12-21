package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.ThanksAdminQuery;
import com.lostfound.project.dto.ThanksAdminVO;
import com.lostfound.project.security.annotation.RequireRole;
import com.lostfound.project.service.ThanksService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端感谢墙运营（admin 专属）：列表筛选 / 精选（联动首页与感谢墙精选区）/ 隐藏违规
 */
@Tag(name = "管理端-感谢墙运营", description = "感谢列表筛选 / 精选与取消精选 / 隐藏与恢复")
@RestController
@RequestMapping("/admin/thanks")
@RequiredArgsConstructor
@Validated
@RequireRole("admin")
public class AdminThanksController {

    private final ThanksService thanksService;

    @Operation(summary = "运营列表", description = "关键词/方向/精选/隐藏组合筛选（含隐藏记录，精选优先）；"
            + "返回全量次级统计（总数/可见/精选/隐藏/平均星级）")
    @GetMapping("/list")
    public Result<ThanksAdminVO> list(ThanksAdminQuery query) {
        return Result.success(thanksService.adminPage(query));
    }

    @Operation(summary = "精选/取消精选", description = "featured=true 上首页精选区与感谢墙精选位并通知发表人；"
            + "隐藏中的记录不可精选")
    @PutMapping("/{id}/featured")
    public Result<Void> setFeatured(@PathVariable Long id, @RequestParam Boolean featured) {
        thanksService.setFeatured(id, Boolean.TRUE.equals(featured));
        return Result.success(Boolean.TRUE.equals(featured) ? "已精选，前台精选区即刻展示" : "已取消精选", null);
    }

    @Operation(summary = "隐藏/恢复", description = "hidden=true 前台即刻不可见（连带取消精选）并通知发表人；恢复后重新展示")
    @PutMapping("/{id}/hidden")
    public Result<Void> setHidden(@PathVariable Long id, @RequestParam Boolean hidden) {
        thanksService.setHidden(id, Boolean.TRUE.equals(hidden));
        return Result.success(Boolean.TRUE.equals(hidden) ? "已隐藏，前台即刻不可见" : "已恢复展示", null);
    }
}
