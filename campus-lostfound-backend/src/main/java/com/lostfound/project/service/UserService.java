package com.lostfound.project.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.lostfound.project.dto.PageRequest;
import com.lostfound.project.entity.User;

/**
 * 用户服务接口
 * 
 */
public interface UserService extends IService<User> {

    /**
     * 用户登录
     */
    User login(String username, String password);

    /**
     * 用户注册（默认普通用户角色）
     */
    User register(User user);

    /**
     * 用户注册并指定角色（管理端创建账号用；公开注册必须传 user）
     */
    User register(User user, String defaultRole);

    /**
     * 校验角色字面量是否为三角色之一（user/staff/admin）
     */
    boolean isValidRole(String role);

    /**
     * 切换用户角色（管理端；不允许操作自己的角色）
     */
    boolean updateRole(Long userId, String role);
    
    /**
     * 根据用户名查询用户
     */
    User getByUsername(String username);
    
    /**
     * 根据邮箱查询用户
     */
    User getByEmail(String email);
    
    /**
     * 分页查询用户
     */
    Page<User> getUserPage(PageRequest pageRequest);
    
    /**
     * 更新用户密码
     */
    boolean updatePassword(Long userId, String oldPassword, String newPassword);
    
    /**
     * 重置密码
     */
    boolean resetPassword(Long userId, String newPassword);
    
    /**
     * 更新用户状态
     */
    boolean updateStatus(Long userId, Integer status);
    
}