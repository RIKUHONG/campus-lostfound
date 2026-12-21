package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.LocationNode;
import com.lostfound.project.dto.SortOrder;
import com.lostfound.project.entity.Location;
import com.lostfound.project.security.annotation.RequireRole;
import com.lostfound.project.service.LocationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 管理端-地点字典维护（校区 → 建筑/区域两级 CRUD 与排序）
 */
@Tag(name = "管理端-地点字典", description = "地点两级 CRUD / 排序 / 引用校验")
@RestController
@RequestMapping("/admin/location")
@RequiredArgsConstructor
@RequireRole("admin")
public class AdminLocationController {

    private final LocationService locationService;

    @Operation(summary = "全量地点树（含停用，带引用统计与全路径）")
    @GetMapping("/tree")
    public Result<List<LocationNode>> tree() {
        return Result.success(locationService.getTree(true));
    }

    @Operation(summary = "新增地点（校区或建筑/区域）")
    @PostMapping
    public Result<Location> create(@RequestBody Location location) {
        return Result.success("地点已创建", locationService.create(location));
    }

    @Operation(summary = "更新地点（名称/类型/排序/状态）")
    @PutMapping("/{id}")
    public Result<Location> update(@PathVariable Long id, @RequestBody Location location) {
        return Result.success("地点已更新", locationService.update(id, location));
    }

    @Operation(summary = "批量调整排序号")
    @PutMapping("/sort")
    public Result<String> updateSort(@RequestBody List<SortOrder> orders) {
        locationService.updateSort(orders);
        return Result.success("排序已保存");
    }

    @Operation(summary = "删除地点（有子级或被引用时拒绝）")
    @DeleteMapping("/{id}")
    public Result<String> delete(@PathVariable Long id) {
        locationService.delete(id);
        return Result.success("地点已删除");
    }
}
