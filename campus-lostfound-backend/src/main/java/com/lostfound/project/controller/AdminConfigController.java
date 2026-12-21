package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.entity.SysConfig;
import com.lostfound.project.security.annotation.RequireRole;
import com.lostfound.project.service.SysConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 管理端-平台参数配置（匹配推送阈值/台账逾期天数等，保存后即时生效）
 */
@Tag(name = "管理端-平台参数", description = "参数读写（缓存即时刷新）")
@RestController
@RequestMapping("/admin/config")
@RequiredArgsConstructor
@RequireRole("admin")
public class AdminConfigController {

    private final SysConfigService sysConfigService;

    @Operation(summary = "全部参数列表")
    @GetMapping("/list")
    public Result<List<SysConfig>> list() {
        return Result.success(sysConfigService.listAll());
    }

    @Operation(summary = "修改参数值（保存后即时生效）")
    @PutMapping("/{key}")
    public Result<SysConfig> update(@PathVariable String key, @RequestBody Map<String, String> body) {
        return Result.success("参数已保存并即时生效", sysConfigService.updateValue(key, body.get("configValue")));
    }

    @Operation(summary = "新增自定义参数")
    @PostMapping
    public Result<SysConfig> create(@RequestBody SysConfig config) {
        return Result.success("参数已创建", sysConfigService.create(config));
    }

    @Operation(summary = "删除自定义参数（内置参数不可删）")
    @DeleteMapping("/{key}")
    public Result<String> delete(@PathVariable String key) {
        sysConfigService.delete(key);
        return Result.success("参数已删除");
    }
}
