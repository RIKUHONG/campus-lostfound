package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.entity.User;
import com.lostfound.project.security.annotation.RequireRole;
import com.lostfound.project.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 角色管理控制器（三角色账号体系：user / staff / admin）
 * 角色为系统内置字面量，不提供增删；仅提供真实分布统计供管理端展示
 */
@Tag(name = "角色管理", description = "三角色统计接口")
@RestController
@RequestMapping({ "/admin/roles", "/role" })
@RequiredArgsConstructor
@RequireRole("admin")
public class RoleController {

    private final UserService userService;

    @Operation(summary = "获取三角色定义与真实用户数统计")
    @GetMapping
    public Result<List<Map<String, Object>>> getRoleList() {
        List<Map<String, Object>> roleList = new ArrayList<>();

        roleList.add(buildRole("admin", "平台管理员", "内容审核、字典参数、认领仲裁与全站运营",
                "#2563EB", "Setting"));
        roleList.add(buildRole("staff", "失物招领处", "实物入库台账、认领核验、招领处通知与看板",
                "#0E9488", "OfficeBuilding"));
        roleList.add(buildRole("user", "师生用户", "发布招领与寻物、AI 匹配、认领申请与感谢互评",
                "#6B7280", "User"));

        return Result.success(roleList);
    }

    private Map<String, Object> buildRole(String code, String name, String description, String color, String icon) {
        long userCount = userService.lambdaQuery().eq(User::getRole, code).count();
        return Map.of(
                "code", code,
                "name", name,
                "description", description,
                "color", color,
                "icon", icon,
                "status", 1,
                "userCount", userCount);
    }
}
