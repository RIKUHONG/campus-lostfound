package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.GuideVO;
import com.lostfound.project.service.GuideService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 办事指南公开接口：前台 /guide 页与 AI 助手指引共用，仅返回上线条目
 */
@Tag(name = "办事指南", description = "FAQ 分类浏览（公开）：发布 / 认领 / 证件类 / 逾期处理 / 认领材料 / 其他")
@RestController
@RequestMapping("/guide")
@RequiredArgsConstructor
public class GuideController {

    private final GuideService guideService;

    @Operation(summary = "指南列表", description = "上线条目按分类 + 排序号升序；category 可选过滤，"
            + "不传返回全部分类供前台分组渲染")
    @GetMapping("/list")
    public Result<List<GuideVO>> list(@RequestParam(required = false) String category) {
        return Result.success(guideService.listOnline(category));
    }
}
