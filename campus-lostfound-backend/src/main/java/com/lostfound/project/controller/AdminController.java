package com.lostfound.project.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lostfound.project.common.Result;
import com.lostfound.project.dto.PageRequest;
import com.lostfound.project.entity.FileInfo;
import com.lostfound.project.entity.User;
import com.lostfound.project.entity.UserProfile;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.security.SecurityUtils;
import com.lostfound.project.security.annotation.RequireRole;
import com.lostfound.project.service.FileService;
import com.lostfound.project.service.UserProfileService;
import com.lostfound.project.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理员控制器
 * 
 */
@Tag(name = "管理员管理", description = "管理员相关接口")
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@RequireRole("admin")
public class AdminController {
    
    private final UserService userService;
    private final FileService fileService;
    private final UserProfileService userProfileService;
    
    @Operation(summary = "获取系统概览统计")
    @GetMapping("/dashboard")
    public Result<Map<String, Object>> getDashboard() {
        Map<String, Object> dashboard = new HashMap<>();
        
        // 用户统计
        long totalUsers = userService.count();
        long activeUsers = userService.lambdaQuery().eq(User::getStatus, 1).count();
        
        // 文件统计
        long totalFiles = fileService.count();
        long imageFiles = fileService.lambdaQuery().eq(FileInfo::getFileType, "image").count();
        long documentFiles = fileService.lambdaQuery().eq(FileInfo::getFileType, "document").count();
        
        dashboard.put("totalUsers", totalUsers);
        dashboard.put("activeUsers", activeUsers);
        dashboard.put("inactiveUsers", totalUsers - activeUsers);
        dashboard.put("totalFiles", totalFiles);
        dashboard.put("imageFiles", imageFiles);
        dashboard.put("documentFiles", documentFiles);
        dashboard.put("otherFiles", totalFiles - imageFiles - documentFiles);
        
        return Result.success(dashboard);
    }
    
    @Operation(summary = "管理员获取用户列表")
    @GetMapping("/users")
    public Result<Page<User>> getUserList(PageRequest pageRequest) {
        Page<User> userPage = userService.getUserPage(pageRequest);
        // 清除密码字段
        userPage.getRecords().forEach(user -> user.setPassword(null));
        return Result.success(userPage);
    }
    
    @Operation(summary = "管理员创建用户（可指定三角色之一）")
    @PostMapping("/users")
    public Result<User> createUser(@RequestBody User user) {
        try {
            User newUser = userService.register(user, user.getRole());
            return Result.success("用户创建成功", newUser);
        } catch (CustomException e) {
            return Result.error(e.getMessage());
        }
    }

    @Operation(summary = "管理员更新用户信息（白名单字段）")
    @PutMapping("/users/{id}")
    public Result<String> updateUser(@PathVariable Long id, @RequestBody User user) {
        try {
            User existing = userService.getById(id);
            if (existing == null) {
                return Result.error("用户不存在");
            }

            // 角色变更走合法性校验；不允许管理员改动自己的角色，避免自锁
            if (user.getRole() != null && !user.getRole().equals(existing.getRole())) {
                if (id.equals(SecurityUtils.getCurrentUserId())) {
                    return Result.error("不能修改自己的角色");
                }
                if (!userService.isValidRole(user.getRole())) {
                    return Result.error("角色不合法，仅支持 user / staff / admin");
                }
                existing.setRole(user.getRole().trim().toLowerCase());
            }
            if (user.getNickname() != null && !user.getNickname().trim().isEmpty()) {
                existing.setNickname(user.getNickname().trim());
            }
            if (user.getEmail() != null) {
                String email = user.getEmail().trim();
                if (!email.isEmpty()) {
                    User sameEmail = userService.getByEmail(email);
                    if (sameEmail != null && !sameEmail.getId().equals(id)) {
                        return Result.error("邮箱已被其他账号使用");
                    }
                }
                existing.setEmail(email.isEmpty() ? null : email);
            }
            if (user.getPhone() != null) {
                existing.setPhone(user.getPhone().trim().isEmpty() ? null : user.getPhone().trim());
            }
            if (user.getGender() != null) {
                existing.setGender(user.getGender());
            }
            if (user.getAge() != null) {
                existing.setAge(user.getAge());
            }
            if (user.getBio() != null) {
                existing.setBio(user.getBio().trim());
            }
            if (user.getStatus() != null) {
                if (id.equals(SecurityUtils.getCurrentUserId()) && user.getStatus() == 0) {
                    return Result.error("不能禁用自己的账户");
                }
                existing.setStatus(user.getStatus());
            }
            existing.setUpdateTime(LocalDateTime.now());
            boolean updated = userService.updateById(existing);
            if (!updated) {
                return Result.error("用户信息更新失败");
            }

            // 同步师生身份档案（学号/院系）
            UserProfile param = user.getProfile();
            if (param != null) {
                UserProfile profile = userProfileService.getOrCreateByUserId(id);
                if (param.getStudentNo() != null) {
                    profile.setStudentNo(param.getStudentNo().trim().isEmpty() ? null : param.getStudentNo().trim());
                }
                if (param.getDepartment() != null) {
                    profile.setDepartment(param.getDepartment().trim().isEmpty() ? null : param.getDepartment().trim());
                }
                profile.setUpdateTime(LocalDateTime.now());
                userProfileService.updateById(profile);
            }
            return Result.success("用户信息更新成功");
        } catch (CustomException e) {
            return Result.error(e.getMessage());
        } catch (Exception e) {
            return Result.error("用户信息更新失败");
        }
    }

    @Operation(summary = "管理员切换用户角色（user/staff/admin）")
    @PutMapping("/users/{id}/role")
    public Result<String> updateUserRole(@PathVariable Long id, @RequestParam String role) {
        try {
            if (id.equals(SecurityUtils.getCurrentUserId())) {
                return Result.error("不能修改自己的角色");
            }
            boolean updated = userService.updateRole(id, role);
            if (updated) {
                return Result.success("角色已更新，该用户重新登录后进入对应端");
            }
            return Result.error("角色更新失败");
        } catch (CustomException e) {
            return Result.error(e.getMessage());
        }
    }

    @Operation(summary = "管理员删除用户")
    @DeleteMapping("/users/{id}")
    public Result<String> deleteUser(@PathVariable Long id) {
        if (id.equals(SecurityUtils.getCurrentUserId())) {
            return Result.error("不能删除自己的账户");
        }
        boolean deleted = userService.removeById(id);
        if (deleted) {
            return Result.success("用户删除成功");
        } else {
            return Result.error("用户删除失败");
        }
    }
    
    @Operation(summary = "管理员批量删除用户")
    @DeleteMapping("/users/batch")
    public Result<String> batchDeleteUsers(@RequestBody List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Result.error("请选择要删除的用户");
        }
        boolean deleted = userService.removeByIds(userIds);
        if (deleted) {
            return Result.success("批量删除成功，共删除 " + userIds.size() + " 个用户");
        } else {
            return Result.error("批量删除失败");
        }
    }
    
    @Operation(summary = "管理员更新用户状态")
    @PutMapping("/users/{id}/status")
    public Result<String> updateUserStatus(@PathVariable Long id, @RequestParam Integer status) {
        if (id.equals(SecurityUtils.getCurrentUserId()) && status != null && status == 0) {
            return Result.error("不能禁用自己的账户");
        }
        boolean updated = userService.updateStatus(id, status);
        if (updated) {
            return Result.success("用户状态更新成功");
        } else {
            return Result.error("用户状态更新失败");
        }
    }
    
    @Operation(summary = "管理员重置用户密码")
    @PutMapping("/users/{id}/reset-password")
    public Result<String> resetUserPassword(@PathVariable Long id, @RequestParam String newPassword) {
        boolean reset = userService.resetPassword(id, newPassword);
        if (reset) {
            return Result.success("密码重置成功");
        } else {
            return Result.error("密码重置失败");
        }
    }
    
    @Operation(summary = "管理员获取文件列表")
    @GetMapping("/files")
    public Result<Page<FileInfo>> getFileList(PageRequest pageRequest,
                                             @RequestParam(value = "userId", required = false) Long userId,
                                             @RequestParam(value = "fileType", required = false) String fileType) {
        Page<FileInfo> filePage = fileService.getFilePage(pageRequest, userId, fileType);
        return Result.success(filePage);
    }
    
    @Operation(summary = "管理员删除文件")
    @DeleteMapping("/files/{id}")
    public Result<String> deleteFile(@PathVariable Long id) {
        // 管理员可以删除任意文件，这里传入一个特殊的管理员ID
        boolean deleted = fileService.removeById(id);
        if (deleted) {
            return Result.success("文件删除成功");
        } else {
            return Result.error("文件删除失败");
        }
    }
    
    @Operation(summary = "获取系统信息")
    @GetMapping("/system/info")
    public Result<Map<String, Object>> getSystemInfo() {
        Map<String, Object> systemInfo = new HashMap<>();
        systemInfo.put("systemName", "拾光寻物 - 校园失物招领平台");
        systemInfo.put("version", "1.0.0");
        systemInfo.put("javaVersion", System.getProperty("java.version"));
        systemInfo.put("osName", System.getProperty("os.name"));
        systemInfo.put("osArch", System.getProperty("os.arch"));
        
        // 内存信息
        Runtime runtime = Runtime.getRuntime();
        long totalMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long usedMemory = totalMemory - freeMemory;
        
        Map<String, Object> memoryInfo = new HashMap<>();
        memoryInfo.put("total", totalMemory / 1024 / 1024 + " MB");
        memoryInfo.put("used", usedMemory / 1024 / 1024 + " MB");
        memoryInfo.put("free", freeMemory / 1024 / 1024 + " MB");
        
        systemInfo.put("memory", memoryInfo);
        
        return Result.success(systemInfo);
    }
    
}