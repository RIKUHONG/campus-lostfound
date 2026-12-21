package com.lostfound.project.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.lostfound.project.common.Constants;
import com.lostfound.project.dto.PageRequest;
import com.lostfound.project.entity.User;
import com.lostfound.project.entity.UserProfile;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.mapper.UserMapper;
import com.lostfound.project.service.UserProfileService;
import com.lostfound.project.service.UserService;
import com.lostfound.project.utils.JwtUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 用户服务实现类
 *
 */
@Service
@RequiredArgsConstructor
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private static final Set<String> VALID_ROLES = Set.of(Constants.ROLE_USER, Constants.ROLE_STAFF, Constants.ROLE_ADMIN);

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final UserProfileService userProfileService;

    @Override
    public User login(String username, String password) {
        if (StrUtil.isBlank(username) || StrUtil.isBlank(password)) {
            throw new CustomException("用户名和密码不能为空");
        }

        User user = userMapper.selectByUsername(username);
        if (user == null) {
            throw new CustomException("用户不存在");
        }

        if (user.getStatus() == 0) {
            throw new CustomException("账户已被禁用");
        }

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new CustomException("密码错误");
        }

        // 生成JWT token
        String token = JwtUtils.generateToken(user.getId().toString(), user.getUsername());
        user.setToken(token);
        user.setPassword(null); // 清除密码字段

        return user;
    }

    @Override
    public User register(User user) {
        return register(user, Constants.ROLE_USER);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public User register(User user, String defaultRole) {
        if (StrUtil.isBlank(user.getUsername()) || StrUtil.isBlank(user.getPassword())) {
            throw new CustomException("用户名和密码不能为空");
        }

        // 公开注册与管理端创建都只允许三角色字面量，缺省回落为普通用户
        String role = StrUtil.blankToDefault(defaultRole, Constants.ROLE_USER).trim().toLowerCase();
        if (!isValidRole(role)) {
            throw new CustomException("角色不合法，仅支持 user / staff / admin");
        }

        // 检查用户名是否已存在
        if (userMapper.selectByUsername(user.getUsername()) != null) {
            throw new CustomException("用户名已存在");
        }

        // 检查邮箱是否已存在
        if (StrUtil.isNotBlank(user.getEmail()) && userMapper.selectByEmail(user.getEmail()) != null) {
            throw new CustomException("邮箱已存在");
        }

        // 设置默认值
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setRole(role);
        user.setStatus(user.getStatus() == null ? 1 : user.getStatus());
        user.setAvatar(StrUtil.blankToDefault(user.getAvatar(), Constants.DEFAULT_AVATAR));
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
        user.setDeleted(0);

        if (userMapper.insert(user) <= 0) {
            throw new CustomException("注册失败");
        }

        // 注册成功自动创建师生身份档案（可携带注册时填写的学号/院系）
        UserProfile init = user.getProfile();
        UserProfile profile = userProfileService.getOrCreateByUserId(user.getId());
        if (init != null && (StrUtil.isNotBlank(init.getStudentNo()) || StrUtil.isNotBlank(init.getDepartment()))) {
            profile.setStudentNo(StrUtil.blankToDefault(StrUtil.trim(init.getStudentNo()), null));
            profile.setDepartment(StrUtil.blankToDefault(StrUtil.trim(init.getDepartment()), null));
            userProfileService.updateById(profile);
        }

        user.setPassword(null); // 清除密码字段
        user.setProfile(profile);
        return user;
    }

    @Override
    public boolean isValidRole(String role) {
        return role != null && VALID_ROLES.contains(role.trim().toLowerCase());
    }

    @Override
    public boolean updateRole(Long userId, String role) {
        if (!isValidRole(role)) {
            throw new CustomException("角色不合法，仅支持 user / staff / admin");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new CustomException("用户不存在");
        }
        String normalized = role.trim().toLowerCase();
        if (normalized.equals(user.getRole())) {
            return true;
        }
        user.setRole(normalized);
        user.setUpdateTime(LocalDateTime.now());
        return userMapper.updateById(user) > 0;
    }

    @Override
    public User getByUsername(String username) {
        return userMapper.selectByUsername(username);
    }

    @Override
    public User getByEmail(String email) {
        return userMapper.selectByEmail(email);
    }

    @Override
    public Page<User> getUserPage(PageRequest pageRequest) {
        Page<User> page = new Page<>(pageRequest.getPageNum(), pageRequest.getPageSize());

        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("deleted", 0);

        if (StrUtil.isNotBlank(pageRequest.getKeyword())) {
            queryWrapper.and(wrapper -> wrapper
                    .like("username", pageRequest.getKeyword())
                    .or()
                    .like("nickname", pageRequest.getKeyword())
                    .or()
                    .like("email", pageRequest.getKeyword()));
        }
        
        if (StrUtil.isNotBlank(pageRequest.getRole())) {
            queryWrapper.eq("role", pageRequest.getRole());
        }
        
        if (pageRequest.getStatus() != null) {
            queryWrapper.eq("status", pageRequest.getStatus());
        }

        queryWrapper.orderByDesc("create_time");
        Page<User> result = this.page(page, queryWrapper);

        // 批量关联师生身份档案（列表展示学号/院系）
        List<Long> userIds = result.getRecords().stream().map(User::getId).toList();
        Map<Long, UserProfile> profileMap = userProfileService.mapByUserIds(userIds);
        result.getRecords().forEach(u -> u.setProfile(profileMap.get(u.getId())));

        return result;
    }

    @Override
    public boolean updatePassword(Long userId, String oldPassword, String newPassword) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new CustomException("用户不存在");
        }

        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new CustomException("原密码错误");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        user.setUpdateTime(LocalDateTime.now());

        return userMapper.updateById(user) > 0;
    }

    @Override
    public boolean resetPassword(Long userId, String newPassword) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new CustomException("用户不存在");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        user.setUpdateTime(LocalDateTime.now());

        return userMapper.updateById(user) > 0;
    }

    @Override
    public boolean updateStatus(Long userId, Integer status) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new CustomException("用户不存在");
        }

        user.setStatus(status);
        user.setUpdateTime(LocalDateTime.now());

        return userMapper.updateById(user) > 0;
    }

}