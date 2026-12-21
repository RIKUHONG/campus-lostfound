package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.GuideSaveRequest;
import com.lostfound.project.dto.GuideVO;
import com.lostfound.project.security.annotation.RequireRole;
import com.lostfound.project.service.GuideService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端办事指南维护（admin 专属）：新增 FAQ 后前台 /guide 即刻可见
 */
@Tag(name = "管理端-办事指南", description = "FAQ 增删改 / 上下线 / 分类内排序")
@RestController
@RequestMapping("/admin/guide")
@RequiredArgsConstructor
@Validated
@RequireRole("admin")
public class AdminGuideController {

    private final GuideService guideService;

    @Operation(summary = "维护列表", description = "全量含下线条目；分类/关键词/状态组合筛选")
    @GetMapping("/list")
    public Result<List<GuideVO>> list(@RequestParam(required = false) String category,
                                      @RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) Integer status) {
        return Result.success(guideService.adminList(category, keyword, status));
    }

    @Operation(summary = "新增指南", description = "问题/答案过敏感词；排序为空追加到分类末尾")
    @PostMapping
    public Result<GuideVO> create(@Valid @RequestBody GuideSaveRequest request) {
        return Result.success("已新增并上线，前台即刻可见", guideService.create(request));
    }

    @Operation(summary = "编辑指南", description = "跨分类调整时排序重排到目标分类末尾")
    @PutMapping("/{id}")
    public Result<GuideVO> update(@PathVariable Long id, @Valid @RequestBody GuideSaveRequest request) {
        return Result.success("已保存", guideService.update(id, request));
    }

    @Operation(summary = "删除指南", description = "逻辑删除，前台与 AI 检索即刻不可见")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        guideService.delete(id);
        return Result.success("已删除", null);
    }

    @Operation(summary = "上线/下线", description = "下线后前台指南页与 AI 助手检索同步不可见")
    @PutMapping("/{id}/status")
    public Result<GuideVO> setStatus(@PathVariable Long id, @RequestParam Integer status) {
        GuideVO vo = guideService.setStatus(id, status);
        return Result.success(status == 1 ? "已上线，前台即刻可见" : "已下线，前台即刻隐藏", vo);
    }

    @Operation(summary = "分类内上移/下移", description = "与相邻条目交换并重写该分类排序号；返回重排后列表")
    @PutMapping("/{id}/move")
    public Result<List<GuideVO>> move(@PathVariable Long id, @RequestParam String direction) {
        return Result.success("排序已更新", guideService.move(id, direction));
    }
}
