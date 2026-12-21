package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.CategoryNode;
import com.lostfound.project.dto.SortOrder;
import com.lostfound.project.entity.Category;
import com.lostfound.project.security.annotation.RequireRole;
import com.lostfound.project.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 管理端-物品分类字典维护（两级增删改查与排序，证件卡类标记）
 */
@Tag(name = "管理端-分类字典", description = "分类两级 CRUD / 排序 / 引用校验")
@RestController
@RequestMapping("/admin/category")
@RequiredArgsConstructor
@RequireRole("admin")
public class AdminCategoryController {

    private final CategoryService categoryService;

    @Operation(summary = "全量分类树（含停用，带引用统计）")
    @GetMapping("/tree")
    public Result<List<CategoryNode>> tree() {
        return Result.success(categoryService.getTree(true));
    }

    @Operation(summary = "新增分类（大类或子类）")
    @PostMapping
    public Result<Category> create(@RequestBody Category category) {
        return Result.success("分类已创建", categoryService.create(category));
    }

    @Operation(summary = "更新分类（名称/排序/证件标记/状态）")
    @PutMapping("/{id}")
    public Result<Category> update(@PathVariable Long id, @RequestBody Category category) {
        return Result.success("分类已更新", categoryService.update(id, category));
    }

    @Operation(summary = "批量调整排序号")
    @PutMapping("/sort")
    public Result<String> updateSort(@RequestBody List<SortOrder> orders) {
        categoryService.updateSort(orders);
        return Result.success("排序已保存");
    }

    @Operation(summary = "删除分类（有子类或被引用时拒绝）")
    @DeleteMapping("/{id}")
    public Result<String> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return Result.success("分类已删除");
    }
}
