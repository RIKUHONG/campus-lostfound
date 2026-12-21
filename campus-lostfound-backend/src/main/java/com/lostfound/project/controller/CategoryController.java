package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.CategoryNode;
import com.lostfound.project.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 物品分类字典控制器（前台公开：发布表单级联与大厅筛选共用）
 */
@Tag(name = "物品分类字典", description = "分类树查询（公开）")
@RestController
@RequestMapping("/category")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @Operation(summary = "启用的分类树（两级，前台级联/筛选用）")
    @GetMapping("/tree")
    public Result<List<CategoryNode>> tree() {
        return Result.success(categoryService.getTree(false));
    }
}
