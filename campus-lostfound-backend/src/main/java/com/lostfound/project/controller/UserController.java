package com.lostfound.project.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lostfound.project.common.Result;
import com.lostfound.project.dto.PageRequest;
import com.lostfound.project.dto.UpdateAvatarRequest;
import com.lostfound.project.entity.User;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.security.SecurityUtils;
import com.lostfound.project.service.UserProfileService;
import com.lostfound.project.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

/**
 * 用户控制器
 * 
 */
@Tag(name = "用户管理", description = "用户相关接口")
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final UserProfileService userProfileService;

    @Operation(summary = "获取当前用户基本信息与师生身份档案")
    @GetMapping("/profile/detail")
    public Result<User> getProfileDetail() {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId();
            if (currentUserId == null) {
                return Result.error("401", "用户未认证");
            }
            return Result.success(userProfileService.getProfileDetail(currentUserId));
        } catch (CustomException e) {
            return Result.error(e.getMessage());
        } catch (Exception e) {
            return Result.error("获取个人资料失败");
        }
    }

    @Operation(summary = "保存当前用户基本信息与师生身份档案")
    @PutMapping("/profile/detail")
    public Result<User> updateProfileDetail(@RequestBody User user) {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId();
            if (currentUserId == null) {
                return Result.error("401", "用户未认证");
            }
            User updated = userProfileService.updateProfileDetail(currentUserId, user);
            return Result.success("保存成功", updated);
        } catch (CustomException e) {
            return Result.error(e.getMessage());
        } catch (Exception e) {
            return Result.error("保存个人资料失败");
        }
    }

    @Operation(summary = "获取当前用户信息")
    @GetMapping("/info")
    public Result<User> getUserInfo() {
        try {
            User currentUser = SecurityUtils.getCurrentUser();
            if (currentUser != null) {
                currentUser.setPassword(null); // 清除密码字段
                return Result.success(currentUser);
            } else {
                return Result.error("401", "用户未认证");
            }
        } catch (Exception e) {
            return Result.error("401", "获取用户信息失败");
        }
    }

    @Operation(summary = "获取当前用户信息")
    @GetMapping("/profile")
    public Result<User> getProfile() {
        // 兼容旧接口，调用新的getUserInfo方法
        return getUserInfo();
    }

    @Operation(summary = "更新用户信息")
    @PutMapping({ "/profile", "/update" }) // 支持两个路径，兼容测试用例
    public Result<String> updateProfile(@RequestBody User user) {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId();
            if (currentUserId == null) {
                return Result.error("401", "用户未认证");
            }

            // 获取当前用户信息
            User existingUser = userService.getById(currentUserId);
            if (existingUser == null) {
                return Result.error("404", "用户不存在");
            }

            // 只更新非空字段，避免覆盖现有数据
            boolean updated = false;
            if (user.getNickname() != null && !user.getNickname().trim().isEmpty()) {
                existingUser.setNickname(user.getNickname().trim());
                updated = true;
            }
            if (user.getEmail() != null && !user.getEmail().trim().isEmpty()) {
                existingUser.setEmail(user.getEmail().trim());
                updated = true;
            }
            if (user.getPhone() != null && !user.getPhone().trim().isEmpty()) {
                existingUser.setPhone(user.getPhone().trim());
                updated = true;
            }
            if (user.getGender() != null && !user.getGender().trim().isEmpty()) {
                existingUser.setGender(user.getGender().trim());
                updated = true;
            }
            if (user.getAge() != null) {
                existingUser.setAge(user.getAge());
                updated = true;
            }
            if (user.getBio() != null) {
                existingUser.setBio(user.getBio().trim());
                updated = true;
            }

            if (updated) {
                // 设置更新时间
                existingUser.setUpdateTime(java.time.LocalDateTime.now());

                boolean result = userService.updateById(existingUser);
                if (result) {
                    return Result.success("更新成功");
                } else {
                    return Result.error("更新失败");
                }
            } else {
                return Result.success("没有需要更新的信息");
            }
        } catch (Exception e) {
            return Result.error("更新用户信息失败: " + e.getMessage());
        }
    }

    @Operation(summary = "更新用户头像")
    @PutMapping("/avatar")
    public Result<User> updateAvatar(@RequestBody UpdateAvatarRequest request) {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId();
            if (currentUserId == null) {
                return Result.error("401", "用户未认证");
            }

            User user = new User();
            user.setId(currentUserId);
            user.setAvatar(request.getAvatarUrl());

            boolean updated = userService.updateById(user);
            if (updated) {
                User updatedUser = userService.getById(currentUserId);
                if (updatedUser != null) {
                    updatedUser.setPassword(null);
                    return Result.success("头像更新成功", updatedUser);
                }
                return Result.error("获取更新后的用户信息失败");
            } else {
                return Result.error("头像更新失败");
            }
        } catch (Exception e) {
            return Result.error("头像更新失败: " + e.getMessage());
        }
    }

    @Operation(summary = "修改密码")
    @PutMapping("/password")
    public Result<String> updatePassword(
            @RequestParam String oldPassword,
            @RequestParam String newPassword) {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId();
            if (currentUserId == null) {
                return Result.error("401", "用户未认证");
            }

            boolean updated = userService.updatePassword(currentUserId, oldPassword, newPassword);
            if (updated) {
                return Result.success("密码修改成功");
            } else {
                return Result.error("密码修改失败");
            }
        } catch (Exception e) {
            return Result.error("密码修改失败: " + e.getMessage());
        }
    }

    @Operation(summary = "分页查询用户列表")
    @GetMapping("/page")
    public Result<Page<User>> getUserPage(PageRequest pageRequest) {
        Page<User> userPage = userService.getUserPage(pageRequest);
        return Result.success(userPage);
    }

    @Operation(summary = "根据ID获取用户")
    @GetMapping("/{id}")
    public Result<User> getById(@PathVariable Long id) {
        try {
            // 检查权限：管理员可以查看任何用户，普通用户只能查看自己
            if (!SecurityUtils.canAccessUser(id)) {
                return Result.error("403", "无权限访问该用户信息");
            }

            User user = userService.getById(id);
            if (user != null) {
                user.setPassword(null); // 清除密码字段
                return Result.success(user);
            } else {
                return Result.error("404", "用户不存在");
            }
        } catch (Exception e) {
            return Result.error("查询用户失败: " + e.getMessage());
        }
    }

    @Operation(summary = "删除用户")
    @DeleteMapping("/{id}")
    public Result<String> deleteUser(@PathVariable Long id) {
        try {
            // 防止管理员删除自己
            Long currentUserId = SecurityUtils.getCurrentUserId();
            if (id.equals(currentUserId)) {
                return Result.error("不能删除自己的账户");
            }

            boolean deleted = userService.removeById(id);
            if (deleted) {
                return Result.success("删除成功");
            } else {
                return Result.error("删除失败");
            }
        } catch (Exception e) {
            return Result.error("删除失败: " + e.getMessage());
        }
    }

    @Operation(summary = "更新用户状态")
    @PutMapping("/{id}/status")
    public Result<String> updateStatus(@PathVariable Long id, @RequestParam Integer status) {
        try {
            // 防止管理员禁用自己
            Long currentUserId = SecurityUtils.getCurrentUserId();
            if (id.equals(currentUserId) && status == 0) {
                return Result.error("不能禁用自己的账户");
            }

            boolean updated = userService.updateStatus(id, status);
            if (updated) {
                return Result.success("状态更新成功");
            } else {
                return Result.error("状态更新失败");
            }
        } catch (Exception e) {
            return Result.error("状态更新失败: " + e.getMessage());
        }
    }

    @Operation(summary = "重置用户密码")
    @PutMapping("/{id}/reset-password")
    public Result<String> resetPassword(@PathVariable Long id, @RequestParam String newPassword) {
        try {
            boolean reset = userService.resetPassword(id, newPassword);
            if (reset) {
                return Result.success("密码重置成功");
            } else {
                return Result.error("密码重置失败");
            }
        } catch (Exception e) {
            return Result.error("密码重置失败: " + e.getMessage());
        }
    }
}