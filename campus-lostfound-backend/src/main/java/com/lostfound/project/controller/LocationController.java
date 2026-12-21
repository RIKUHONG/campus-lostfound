package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.LocationNode;
import com.lostfound.project.service.LocationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 地点字典控制器（前台公开：发布表单级联选择与大厅筛选共用）
 */
@Tag(name = "地点字典", description = "地点树查询（公开）")
@RestController
@RequestMapping("/location")
@RequiredArgsConstructor
public class LocationController {

    private final LocationService locationService;

    @Operation(summary = "启用的地点树（校区 → 建筑/区域，前台级联/筛选用）")
    @GetMapping("/tree")
    public Result<List<LocationNode>> tree() {
        return Result.success(locationService.getTree(false));
    }
}
